package org.menagerie.tilemap

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform