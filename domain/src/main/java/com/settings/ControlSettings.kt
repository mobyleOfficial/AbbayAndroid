package com.settings

enum class ShortInterruptionBehavior { PAUSE, LOWER_VOLUME }

enum class HeadsetSkipAction { SKIP, CHAPTER, TRACK }

enum class HeadsetLongPressAction { BOOKMARK, SLEEP_TIMER, NONE }

/** What the player's screen lock still lets through. */
enum class ScreenLockMode { EVERYTHING, ALL_BUT_PLAY_PAUSE }
