package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.lmr.Maids;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.entity.littlemaid.mode.EntityModeBase;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

/**
 * The Miner job ("mining buddy"): a pickaxe in her hand. While she follows you, when you break an ore (ore dictionary
 * {@code ore*}, plus {@code miner.ores}) she mines the rest of that vein: the same ore touching it, within 16 blocks,
 * at most {@code miner.maxVein}, if her pickaxe can harvest it. Each block is broken as a player breaks it, through
 * her avatar (claims can refuse; Fortune and Silk Touch apply; the pickaxe wears), and she takes the drops. She stops
 * before her pickaxe breaks. Underground she lights dark spots with torches from her inventory. She never touches
 * anything but the ore.
 *
 * <p>Strip mining: sneak-right-click her with a pickaxe and she strip mines from where she stands, at that height, the
 * way you face: a 2-high, 1-wide main tunnel {@code miner.tunnelLength} long, with 2-high side branches
 * {@code miner.branchLength} long to both sides every 3 blocks. She goes free (home where she started) to do it. She
 * keeps the ore she digs and mines any ore vein she uncovers within reach; stone, dirt and gravel drop and stay. A
 * torch goes on the main tunnel's wall every 8 blocks. She never digs into water or lava: a branch ends at a block
 * that touches a fluid, and the main tunnel stops there. She stops, and tells you, when the tunnel is done, her
 * pickaxe is nearly broken, her inventory is full, she is out of torches, or she can't dig on. Sneak-right-click her
 * with an empty hand to stop her.
 */
public class MinerMode extends TriggerJob {

    public static final String MODE = "Miner";
    static final int VEIN_RANGE = 16;
    static final double REACH_SQ = 4.0 * 4.0;
    static final int SWINGS = 3;
    static final int GIVE_UP = 300;

    static final int BRANCH_EVERY = 3;
    static final int TORCH_EVERY = 8;
    /** Uncovered ore this close to the tunnel block she just dug (squared) is hers to mine. */
    static final double EXPOSED_SQ = 3.0 * 3.0;
    private static final String NBT_START = "maidcompanions:stripStart";
    private static final String NBT_FACING = "maidcompanions:stripFacing";
    private static final String NBT_INDEX = "maidcompanions:stripIndex";

    /** Ore blocks still to mine, in the order found. */
    final List<BlockPos> vein = new ArrayList<BlockPos>();
    private boolean warned;

    /** The strip mine she is digging: where it starts, which way, its 2-high cells in digging order, the next one. */
    @Nullable
    private BlockPos stripStart;
    private EnumFacing stripFacing = EnumFacing.NORTH;
    final List<Cell> cells = new ArrayList<Cell>();
    int index;

    /** One 2-high spot of the strip mine: its lower block, where she stands to dig it, its branch (0: main tunnel). */
    static final class Cell {
        final BlockPos lower;
        final BlockPos stand;
        final int group;
        /** Its distance along the main tunnel, or 0 in a branch. */
        final int along;

        Cell(BlockPos lower, BlockPos stand, int group, int along) {
            this.lower = lower;
            this.stand = stand;
            this.group = group;
            this.along = along;
        }
    }

    public MinerMode(EntityLittleMaid maid) {
        super(maid, MODE);
    }

    @Override
    protected String[] triggerIds() {
        return ModConfig.miner.triggers;
    }

    @Override
    protected Class<?> triggerClass() {
        return ItemPickaxe.class;
    }

    @Override
    public int priority() {
        return 6580;
    }

    /** Her torches stay with her: no porter takes or stores them. */
    @Override
    public boolean isCancelPutChestItemStack(String mode, ItemStack stack, int slot) {
        return MODE.equals(mode) && stack.getItem() == Item.getItemFromBlock(Blocks.TORCH);
    }

    @Override
    protected void addGoals(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        defaultMove.addTask(26, new Mine(this));
        defaultMove.addTask(27, new Light(this));
        defaultMove.addTask(28, new Strip(this));
    }

    /** Whether she has a strip mine to dig. */
    public boolean stripping() {
        return stripStart != null;
    }

    /** Where her strip mine starts, or null. */
    @Nullable
    public BlockPos stripStart() {
        return stripStart;
    }

    /** Sneak-right-click with a pickaxe starts a strip mine; with an empty hand it stops hers. */
    @Override
    public boolean preInteract(EntityPlayer player, ItemStack stack) {
        if (!player.isSneaking() || !working() || !owner.isMaidContractOwner(player)) {
            return false;
        }
        if (stack.getItem() instanceof ItemPickaxe || isTriggerItem(MODE, stack)) {
            if (!owner.world.isRemote) {
                strip(new BlockPos(owner), player.getHorizontalFacing());
                tell(new TextComponentTranslation("maidcompanions.miner.strip", stripStart.getY(),
                        new TextComponentTranslation("maidcompanions.direction." + stripFacing.getName())), true);
            }
            return true;
        }
        if (stack.isEmpty() && stripping()) {
            if (!owner.world.isRemote) {
                end("maidcompanions.miner.stripstop");
            }
            return true;
        }
        return false;
    }

    /** Starts a strip mine from {@code start}, heading {@code facing}; she goes free, her home at the start. */
    public void strip(BlockPos start, EnumFacing facing) {
        plan(start.toImmutable(), facing.getAxis().isHorizontal() ? facing : EnumFacing.NORTH);
        index = 0;
        vein.clear();
        owner.setFreedom(true);
        owner.setHomePosAndDistance(stripStart, (int) owner.getMaximumHomeDistance());
    }

    private void plan(BlockPos start, EnumFacing facing) {
        stripStart = start;
        stripFacing = facing;
        cells.clear();
        int length = ModConfig.miner.tunnelLength;
        int branch = ModConfig.miner.branchLength;
        int group = 0;
        for (int i = 1; i <= length; i++) {
            BlockPos main = start.offset(facing, i);
            cells.add(new Cell(main, start.offset(facing, i - 1), 0, i));
            if (i % BRANCH_EVERY != 0 || branch <= 0) {
                continue;
            }
            for (EnumFacing side : new EnumFacing[] {facing.rotateYCCW(), facing.rotateY()}) {
                group++;
                for (int j = 1; j <= branch; j++) {
                    cells.add(new Cell(main.offset(side, j), main.offset(side, j - 1), group, 0));
                }
            }
        }
    }

    @Nullable
    Cell cell() {
        return index < cells.size() ? cells.get(index) : null;
    }

    /** A cell she can't dig: its branch ends, or, in the main tunnel, the strip mine does. */
    void cut(Cell cell, String why) {
        if (cell.group == 0) {
            end(why);
            return;
        }
        while (index < cells.size() && cells.get(index).group == cell.group) {
            index++;
        }
    }

    /** Ends the strip mine; she stays free and goes back to her home, where it started. */
    void end(@Nullable String why) {
        stripStart = null;
        cells.clear();
        index = 0;
        if (owner.isFreedom() && owner.getHomePosition() != null) {
            owner.setHomePosAndDistance(owner.getHomePosition(), (int) owner.getMaximumHomeDistance());
        }
        if (why != null) {
            tell(new TextComponentTranslation(why), false);
        }
    }

    private void tell(TextComponentTranslation message, boolean actionBar) {
        EntityPlayer master = owner.getMaidMasterEntity();
        if (master != null) {
            master.sendStatusMessage(message, actionBar);
        }
    }

    /** While strip mining her home range reaches the far end of the tunnel. */
    @Override
    public double getFreedomTrackingRangeSq() {
        double base = super.getFreedomTrackingRangeSq();
        if (!stripping()) {
            return base;
        }
        double reach = ModConfig.miner.tunnelLength + ModConfig.miner.branchLength + 8;
        return Math.max(base, reach * reach);
    }

    /** While strip mining she leaves the stone, dirt and gravel she digs lying where it falls. */
    @Override
    public boolean checkItemStack(ItemStack stack) {
        if (stripping() && stack.getItem() instanceof ItemBlock) {
            Block block = ((ItemBlock) stack.getItem()).getBlock();
            if (!isOre(block.getStateFromMeta(stack.getMetadata()))) {
                return false;
            }
        }
        return super.checkItemStack(stack);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
        if (stripStart != null) {
            nbt.setLong(NBT_START, stripStart.toLong());
            nbt.setInteger(NBT_FACING, stripFacing.getHorizontalIndex());
            nbt.setInteger(NBT_INDEX, index);
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);
        if (nbt.hasKey(NBT_START)) {
            plan(BlockPos.fromLong(nbt.getLong(NBT_START)), EnumFacing.byHorizontalIndex(nbt.getInteger(NBT_FACING)));
            index = nbt.getInteger(NBT_INDEX);
        } else {
            stripStart = null;
            cells.clear();
        }
    }

    /** Ore she just uncovered next to a block she dug: it and its vein, within reach of the tunnel, are hers. */
    void exposed(BlockPos dug, BlockPos near, ItemStack pick) {
        for (EnumFacing f : EnumFacing.values()) {
            BlockPos n = dug.offset(f);
            IBlockState state = owner.world.getBlockState(n);
            if (vein.contains(n) || n.distanceSq(near) > EXPOSED_SQ || !isOre(state) || !canHarvest(pick, state)
                    || wet(owner.world, n)) {
                continue;
            }
            vein.add(n);
            for (BlockPos p : veinFrom(owner.world, n, kind(state.getBlock()))) {
                if (!vein.contains(p) && p.distanceSq(near) <= EXPOSED_SQ && !wet(owner.world, p)) {
                    vein.add(p);
                }
            }
        }
    }

    /** A fluid in it or touching it. */
    static boolean wet(World world, BlockPos p) {
        if (liquid(world, p)) {
            return true;
        }
        for (EnumFacing f : EnumFacing.values()) {
            if (liquid(world, p.offset(f))) {
                return true;
            }
        }
        return false;
    }

    static boolean liquid(World world, BlockPos p) {
        return world.isBlockLoaded(p) && world.getBlockState(p).getMaterial().isLiquid();
    }

    /** A main slot with a torch, or -1. */
    int torchSlot() {
        Item torch = Item.getItemFromBlock(Blocks.TORCH);
        for (int i = 0; i < Maids.mainSlots(); i++) {
            if (owner.maidInventory.getStackInSlot(i).getItem() == torch) {
                return i;
            }
        }
        return -1;
    }

    /** Places a torch from her inventory as her avatar does, facing {@code facing} (UP: standing). */
    boolean placeTorch(BlockPos at, EnumFacing facing) {
        int slot = torchSlot();
        World world = owner.world;
        if (slot < 0 || !world.isAirBlock(at)) {
            return false;
        }
        EntityPlayer avatar = owner.maidAvatar;
        BlockSnapshot snap = BlockSnapshot.getBlockSnapshot(world, at);
        world.setBlockState(at, Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING, facing), 3);
        if (avatar != null && ForgeEventFactory.onPlayerBlockPlace(avatar, snap, facing, EnumHand.MAIN_HAND).isCanceled()) {
            snap.restore(true, false);
            return false;
        }
        owner.maidInventory.decrStackSize(slot, 1);
        owner.maidInventory.markDirty();
        com.exiledradio.maidcompanions.lmr.Maids.swing(owner);
        world.playSound(null, at, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 0.8F, 1.0F);
        return true;
    }

    /** A torch on the main tunnel's wall at this cell (on the floor where both walls are open). @return false: none left */
    boolean lightTunnel(Cell cell) {
        if (torchSlot() < 0) {
            return false;
        }
        World world = owner.world;
        BlockPos upper = cell.lower.up();
        for (EnumFacing side : new EnumFacing[] {stripFacing.rotateY(), stripFacing.rotateYCCW()}) {
            if (world.isSideSolid(upper.offset(side), side.getOpposite(), false)) {
                placeTorch(upper, side.getOpposite());
                return true;
            }
        }
        if (world.isSideSolid(cell.lower.down(), EnumFacing.UP, false)) {
            placeTorch(cell.lower, EnumFacing.UP);
        }
        return true;
    }

    /** What is left of the vein: for tests. */
    public List<BlockPos> vein() {
        return vein;
    }

    ItemStack pickaxe() {
        ItemStack s = owner.maidInventory.getStackInSlot(InventoryLittleMaid.handInventoryOffset);
        return s.getItem() instanceof ItemPickaxe || isTriggerItem(MODE, s) ? s : ItemStack.EMPTY;
    }

    /** Whether her pickaxe has another block in it (she stops one short of breaking it). */
    boolean pickaxeLasts(ItemStack pick) {
        return !pick.isEmpty() && (!pick.isItemStackDamageable() || pick.getMaxDamage() - pick.getItemDamage() > 1);
    }

    boolean canHarvest(ItemStack pick, IBlockState state) {
        Block block = state.getBlock();
        String tool = block.getHarvestTool(state);
        int need = block.getHarvestLevel(state);
        if (tool == null || need < 0) {
            return true;
        }
        return pick.getItem().getHarvestLevel(pick, tool, owner.maidAvatar, state) >= need;
    }

    /**
     * Breaks a block as a survival player does ({@code PlayerInteractionManager.tryHarvestBlock}'s steps, which can't be
     * called for her avatar: Forge's break hook there sends a packet through the player's connection, and hers has
     * none): the break event (claims can refuse; it sets the experience), removal, the tool's wear, the drops (Fortune
     * and Silk Touch through the tool), the experience.
     */
    boolean harvest(BlockPos pos, IBlockState state, ItemStack pick) {
        World world = owner.world;
        EntityPlayer avatar = owner.maidAvatar;
        if (avatar == null) {
            return false;
        }
        BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(world, pos, state, avatar);
        if (MinecraftForge.EVENT_BUS.post(event)) {
            return false;
        }
        Block block = state.getBlock();
        TileEntity tile = world.getTileEntity(pos);
        boolean canHarvest = block.canHarvestBlock(world, pos, avatar);
        ItemStack copy = pick.copy();
        world.playEvent(null, 2001, pos, Block.getStateId(state));
        boolean removed = block.removedByPlayer(state, world, pos, avatar, canHarvest);
        if (removed) {
            block.onPlayerDestroy(world, pos, state);
        }
        pick.onBlockDestroyed(world, state, pos, avatar);
        if (pick.isEmpty()) {
            owner.maidInventory.setInventorySlotContents(InventoryLittleMaid.handInventoryOffset, ItemStack.EMPTY);
        }
        if (removed && canHarvest) {
            block.harvestBlock(world, avatar, pos, state, tile, copy);
        }
        if (removed && event.getExpToDrop() > 0) {
            block.dropXpOnBlockBreak(world, pos, event.getExpToDrop());
        }
        return removed;
    }

    /** One kind of ore for vein following: lit and unlit redstone ore are one. */
    static Block kind(Block b) {
        return b == Blocks.LIT_REDSTONE_ORE ? Blocks.REDSTONE_ORE : b;
    }

    /** Ore dictionary {@code ore*}, or listed in {@code miner.ores}. */
    public static boolean isOre(IBlockState state) {
        Block block = kind(state.getBlock());
        for (String id : ModConfig.miner.ores) {
            if (block.getRegistryName() != null && block.getRegistryName().toString().equals(id)) {
                return true;
            }
        }
        Item item = Item.getItemFromBlock(block);
        if (item == net.minecraft.init.Items.AIR) {
            return false;
        }
        ItemStack stack = new ItemStack(item, 1, block.damageDropped(state));
        if (stack.isEmpty()) {
            return false;
        }
        for (int id : OreDictionary.getOreIDs(stack)) {
            if (OreDictionary.getOreName(id).startsWith("ore")) {
                return true;
            }
        }
        return false;
    }

    /** The same ore touching {@code origin} (faces, edges and corners), within 16 blocks, at most maxVein, origin left out. */
    static List<BlockPos> veinFrom(World world, BlockPos origin, Block ore) {
        List<BlockPos> found = new ArrayList<BlockPos>();
        Set<BlockPos> seen = new HashSet<BlockPos>();
        ArrayDeque<BlockPos> open = new ArrayDeque<BlockPos>();
        seen.add(origin);
        open.add(origin);
        int max = ModConfig.miner.maxVein;
        while (!open.isEmpty() && found.size() < max) {
            BlockPos at = open.poll();
            for (BlockPos n : BlockPos.getAllInBox(at.add(-1, -1, -1), at.add(1, 1, 1))) {
                BlockPos p = n.toImmutable();
                if (seen.contains(p) || p.distanceSq(origin) > VEIN_RANGE * VEIN_RANGE || !world.isBlockLoaded(p)) {
                    continue;
                }
                seen.add(p);
                if (kind(world.getBlockState(p).getBlock()) == ore) {
                    found.add(p);
                    open.add(p);
                    if (found.size() >= max) {
                        break;
                    }
                }
            }
        }
        return found;
    }

    /** Her master broke an ore: the rest of its vein is hers. */
    void heard(BlockPos origin, Block ore) {
        for (BlockPos p : veinFrom(owner.world, origin, ore)) {
            if (!vein.contains(p)) {
                vein.add(p);
            }
        }
        warned = false;
    }

    /** When her master breaks an ore, their Miners within 16 blocks take its vein. */
    public static final class Events {
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void onBreak(BlockEvent.BreakEvent event) {
            EntityPlayer player = event.getPlayer();
            if (event.isCanceled() || player == null || player instanceof FakePlayer || event.getWorld().isRemote || !isOre(event.getState())) {
                return;
            }
            Block ore = kind(event.getState().getBlock());
            for (EntityLittleMaid maid : Maids.followingNear(player, VEIN_RANGE)) {
                EntityModeBase job = maid.jobController.getActiveModeClass();
                if (job instanceof MinerMode && ((MinerMode) job).working()) {
                    ((MinerMode) job).heard(event.getPos(), ore);
                }
            }
        }
    }

    /** Mines the vein, nearest block first. Steers her path itself (no mutex), like the other work goals. */
    static final class Mine extends EntityAIBase {
        private final MinerMode job;
        private final EntityLittleMaid maid;
        @Nullable
        private BlockPos target;
        private Block ore;
        private int travel;
        private int swings;

        Mine(MinerMode job) {
            this.job = job;
            this.maid = job.owner;
            setMutexBits(0);
        }

        @Override
        public boolean shouldExecute() {
            if (maid.world.isRemote || job.vein.isEmpty()) {
                return false;
            }
            if (!job.working() || maid.isFreedom() && !job.stripping()) {
                job.vein.clear();
                return false;
            }
            return true;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return shouldExecute();
        }

        @Override
        public void resetTask() {
            target = null;
        }

        @Override
        public void updateTask() {
            World world = maid.world;
            ItemStack pick = job.pickaxe();
            if (!job.pickaxeLasts(pick)) {
                if (!job.warned && maid.getMaidMasterEntity() != null) {
                    maid.getMaidMasterEntity().sendStatusMessage(new TextComponentTranslation("maidcompanions.miner.worn"), true);
                    job.warned = true;
                }
                job.vein.clear();
                return;
            }
            if (target == null) {
                target = nearest();
                if (target == null) {
                    return;
                }
                ore = kind(world.getBlockState(target).getBlock());
                travel = 0;
                swings = 0;
            }
            IBlockState state = world.getBlockState(target);
            if (kind(state.getBlock()) != ore || !job.canHarvest(pick, state)) {
                done();
                return;
            }
            maid.getLookHelper().setLookPosition(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 30.0F, 30.0F);
            double d = maid.getDistanceSq(target.getX() + 0.5, target.getY() + 0.5 - maid.getEyeHeight(), target.getZ() + 0.5);
            if (d > REACH_SQ) {
                if (++travel > GIVE_UP) {
                    done();
                } else if (travel % 10 == 1) {
                    maid.getNavigator().tryMoveToXYZ(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
                }
                return;
            }
            maid.getNavigator().clearPath();
            if (travel++ % 5 != 0) {
                return;
            }
            com.exiledradio.maidcompanions.lmr.Maids.swing(maid);
            world.playSound(null, target, state.getBlock().getSoundType(state, world, target, maid).getHitSound(), SoundCategory.BLOCKS, 0.5F, 0.8F);
            if (++swings < SWINGS) {
                return;
            }
            if (job.harvest(target, state, pick)) {
                Work.gather(maid, target, job::checkItemStack);
                maid.maidInventory.markDirty();
            }
            done();
        }

        private void done() {
            job.vein.remove(target);
            target = null;
        }

        @Nullable
        private BlockPos nearest() {
            BlockPos best = null;
            double bestD = Double.MAX_VALUE;
            for (Iterator<BlockPos> it = job.vein.iterator(); it.hasNext(); ) {
                BlockPos p = it.next();
                if (!maid.world.isBlockLoaded(p) || !isOre(maid.world.getBlockState(p))) {
                    it.remove();
                    continue;
                }
                double d = p.distanceSq(maid.getPosition());
                if (d < bestD) {
                    best = p;
                    bestD = d;
                }
            }
            return best;
        }
    }

    /**
     * Digs the strip mine one cell at a time, the upper block first. Waits while she mines an uncovered vein. Steers
     * her path itself (no mutex), like the other work goals.
     */
    static final class Strip extends EntityAIBase {
        /** Breaks in one cell (gravel or sand falling in) before she gives it up. */
        static final int MAX_TRIES = 8;

        private final MinerMode job;
        private final EntityLittleMaid maid;
        private int cellIndex = -1;
        private int travel;
        private int swings;
        private int tries;

        Strip(MinerMode job) {
            this.job = job;
            this.maid = job.owner;
            setMutexBits(0);
        }

        @Override
        public boolean shouldExecute() {
            if (maid.world.isRemote || !job.stripping()) {
                return false;
            }
            if (!MODE.equals(maid.getMaidModeString()) || !maid.isFreedom()) {
                job.end("maidcompanions.miner.stripstop");
                return false;
            }
            return job.working();
        }

        @Override
        public boolean shouldContinueExecuting() {
            return shouldExecute();
        }

        @Override
        public void updateTask() {
            if (!job.vein.isEmpty()) {
                return;
            }
            ItemStack pick = job.pickaxe();
            if (!job.pickaxeLasts(pick)) {
                job.end("maidcompanions.miner.worn");
                return;
            }
            if (!hasRoom()) {
                job.end("maidcompanions.miner.full");
                return;
            }
            Cell cell = job.cell();
            if (cell == null) {
                job.end("maidcompanions.miner.stripdone");
                return;
            }
            if (cellIndex != job.index) {
                cellIndex = job.index;
                travel = 0;
                swings = 0;
                tries = 0;
            }
            World world = maid.world;
            BlockPos upper = cell.lower.up();
            if (wet(cell.lower) || wet(upper)) {
                seal(cell.lower);
                seal(upper);
                job.cut(cell, "maidcompanions.miner.fluid");
                return;
            }
            BlockPos at = solid(upper) ? upper : solid(cell.lower) ? cell.lower : null;
            if (at == null) {
                finish(cell);
                return;
            }
            IBlockState state = world.getBlockState(at);
            if (tries >= MAX_TRIES || state.getBlockHardness(world, at) < 0 || !job.canHarvest(pick, state)) {
                job.cut(cell, "maidcompanions.miner.blocked");
                return;
            }
            maid.getLookHelper().setLookPosition(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 30.0F, 30.0F);
            double d = maid.getDistanceSq(at.getX() + 0.5, at.getY() + 0.5 - maid.getEyeHeight(), at.getZ() + 0.5);
            if (d > REACH_SQ) {
                if (++travel > GIVE_UP) {
                    job.cut(cell, "maidcompanions.miner.blocked");
                } else if (travel % 10 == 1) {
                    maid.getNavigator().tryMoveToXYZ(cell.stand.getX() + 0.5, cell.stand.getY(), cell.stand.getZ() + 0.5, 1.0);
                }
                return;
            }
            maid.getNavigator().clearPath();
            if (travel++ % 5 != 0) {
                return;
            }
            com.exiledradio.maidcompanions.lmr.Maids.swing(maid);
            world.playSound(null, at, state.getBlock().getSoundType(state, world, at, maid).getHitSound(), SoundCategory.BLOCKS, 0.5F, 0.8F);
            if (++swings < SWINGS) {
                return;
            }
            swings = 0;
            tries++;
            boolean ore = isOre(state);
            if (!job.harvest(at, state, pick)) {
                job.cut(cell, "maidcompanions.miner.blocked");
                return;
            }
            if (ore) {
                Work.gather(maid, at, job::checkItemStack);
            }
            maid.maidInventory.markDirty();
            job.exposed(at, upper, pick);
        }

        /** The cell is open: a torch if it is due, then the next. */
        private void finish(Cell cell) {
            if (ModConfig.miner.torches && cell.along > 0 && cell.along % TORCH_EVERY == 0 && !job.lightTunnel(cell)) {
                job.end("maidcompanions.miner.notorches");
                return;
            }
            job.index++;
        }

        private boolean solid(BlockPos p) {
            return maid.world.getBlockState(p).getMaterial().blocksMovement();
        }

        private boolean wet(BlockPos p) {
            return MinerMode.wet(maid.world, p);
        }

        private boolean liquid(BlockPos p) {
            return MinerMode.liquid(maid.world, p);
        }

        /** Fluid in the tunnel's way: cobblestone from her inventory in its place, as her avatar places it. */
        private void seal(BlockPos p) {
            if (!liquid(p)) {
                return;
            }
            Item cobble = Item.getItemFromBlock(Blocks.COBBLESTONE);
            for (int i = 0; i < Maids.mainSlots(); i++) {
                if (maid.maidInventory.getStackInSlot(i).getItem() != cobble) {
                    continue;
                }
                World world = maid.world;
                BlockSnapshot snap = BlockSnapshot.getBlockSnapshot(world, p);
                world.setBlockState(p, Blocks.COBBLESTONE.getDefaultState(), 3);
                if (maid.maidAvatar != null
                        && ForgeEventFactory.onPlayerBlockPlace(maid.maidAvatar, snap, EnumFacing.UP, EnumHand.MAIN_HAND).isCanceled()) {
                    snap.restore(true, false);
                    return;
                }
                maid.maidInventory.decrStackSize(i, 1);
                maid.maidInventory.markDirty();
                return;
            }
        }

        private boolean hasRoom() {
            for (int i = 0; i < Maids.mainSlots(); i++) {
                if (maid.maidInventory.getStackInSlot(i).isEmpty()) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Lights a dark spot at her feet with a torch from her inventory, as her avatar places it. */
    static final class Light extends EntityAIBase {
        private final MinerMode job;
        private final EntityLittleMaid maid;

        Light(MinerMode job) {
            this.job = job;
            this.maid = job.owner;
            setMutexBits(0);
        }

        @Override
        public boolean shouldExecute() {
            return ModConfig.miner.torches && maid.ticksExisted % 10 == 0 && !maid.world.isRemote && job.working() && maid.onGround
                    && !job.stripping();
        }

        @Override
        public boolean shouldContinueExecuting() {
            return false;
        }

        @Override
        public void startExecuting() {
            World world = maid.world;
            BlockPos at = new BlockPos(maid);
            if (world.getLightFor(EnumSkyBlock.BLOCK, at) >= 8 || world.getLightFor(EnumSkyBlock.SKY, at) >= 8
                    || !world.getBlockState(at).getBlock().isReplaceable(world, at) || !world.isAirBlock(at)
                    || !Blocks.TORCH.canPlaceBlockAt(world, at)) {
                return;
            }
            job.placeTorch(at, EnumFacing.UP);
        }
    }
}
