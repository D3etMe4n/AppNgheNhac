package org.example.player;

/**
 * Playback mode controlling queue navigation and repeat behaviour.
 */
public enum PlayMode {

    /** Play queue in order, stop at end. */
    NORMAL,

    /** Shuffle remaining songs in queue randomly. */
    SHUFFLE,

    /** Repeat the current song indefinitely. */
    REPEAT_ONE,

    /** Loop through the entire queue indefinitely. */
    REPEAT_ALL
}
