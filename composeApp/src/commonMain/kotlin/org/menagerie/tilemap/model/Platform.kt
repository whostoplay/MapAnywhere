package org.menagerie.tilemap.model

enum class Platform{
    Desktop,
    Android,
    Web,
    Unknown,
}

expect fun getCurrentPlatform(): Platform