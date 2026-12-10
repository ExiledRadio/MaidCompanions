package com.exiledradio.maidcompanions.selftest;

/**
 * A test that also runs over real server ticks, after the one-tick tests: the world moves mobs, paths and AI as in
 * play. {@link #run} sets it up; then {@link #tick} is called once a server tick until it returns true.
 */
public interface LiveTest extends SelfTest {

    /** One server tick. @return true when done (its checks made) */
    boolean tick(Check check) throws Exception;
}
