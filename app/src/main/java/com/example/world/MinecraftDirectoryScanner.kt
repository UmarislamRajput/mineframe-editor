package com.example.world

import android.os.Environment
import java.io.File

data class DiscoveredExternalWorld(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val isArchive: Boolean
)

data class MinecraftScanResult(
    val accessibleWorlds: List<DiscoveredExternalWorld>,
    val scopedStorageRestricted: Boolean,
    val explanation: String
)

/**
 * Legitimate, Android 11+ Scoped-Storage compliant world scanner for "Select From Minecraft (BETA)".
 * Never attempts to bypass Android/data restrictions; guides user to SAF or .mcworld export when restricted.
 */
object MinecraftDirectoryScanner {
    fun scanAccessibleLocations(): MinecraftScanResult {
        val found = mutableListOf<DiscoveredExternalWorld>()
        val candidates = listOfNotNull(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            File(Environment.getExternalStorageDirectory(), "games/com.mojang/minecraftWorlds")
        )

        var privateDirInaccessible = false
        val androidDataMojang = File(
            Environment.getExternalStorageDirectory(),
            "Android/data/com.mojang.minecraftpe/files/games/com.mojang/minecraftWorlds"
        )
        if (!androidDataMojang.canRead()) {
            privateDirInaccessible = true
        } else {
            scanFolderForWorlds(androidDataMojang, found)
        }

        for (dir in candidates) {
            if (dir.exists() && dir.canRead()) {
                scanFolderForWorlds(dir, found)
            }
        }

        val explanation = if (found.isEmpty() && privateDirInaccessible) {
            "Android 11+ Scoped Storage protects Minecraft's private Android/data folder from direct scanning. " +
                "Export your world as a .mcworld file from Minecraft (Edit World > Export World), then use 'Select World File' to import it directly."
        } else if (found.isEmpty()) {
            "No exported .mcworld files or accessible Minecraft world folders were found in Downloads or Documents. " +
                "Use 'Select World File' to pick your .mcworld file from any location."
        } else {
            "Experimental Beta scanner found ${found.size} accessible world(s). Tap one to import or use Select World File."
        }

        return MinecraftScanResult(
            accessibleWorlds = found,
            scopedStorageRestricted = privateDirInaccessible,
            explanation = explanation
        )
    }

    private fun scanFolderForWorlds(dir: File, out: MutableList<DiscoveredExternalWorld>) {
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isFile && child.name.lowercase().endsWith(".mcworld")) {
                out.add(
                    DiscoveredExternalWorld(
                        name = child.nameWithoutExtension,
                        path = child.absolutePath,
                        sizeBytes = child.length(),
                        isArchive = true
                    )
                )
            } else if (child.isDirectory) {
                val hasDb = File(child, "db").isDirectory
                val hasLevelDat = File(child, "level.dat").isFile
                if (hasDb && hasLevelDat) {
                    val levelNameFile = File(child, "levelname.txt")
                    val worldName = if (levelNameFile.isFile) {
                        levelNameFile.readText().trim().ifEmpty { child.name }
                    } else child.name
                    val totalSize = child.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                    out.add(
                        DiscoveredExternalWorld(
                            name = worldName,
                            path = child.absolutePath,
                            sizeBytes = totalSize,
                            isArchive = false
                        )
                    )
                }
            }
        }
    }
}
