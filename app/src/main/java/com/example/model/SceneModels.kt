package com.example.model

data class ChunkCoord(val x: Int, val z: Int) {
    fun key(): String = "${x}_${z}"
}

data class ChunkData(
    val coord: ChunkCoord,
    val minY: Int,
    val maxY: Int,
    val blocks: ShortArray // indexed by (y - minY) * 256 + z * 16 + x
) {
    val height: Int get() = (maxY - minY + 1).coerceAtLeast(1)

    fun getBlock(lx: Int, y: Int, lz: Int): Short {
        if (lx !in 0..15 || lz !in 0..15 || y < minY || y > maxY) return BlockRegistry.AIR
        val idx = (y - minY) * 256 + lz * 16 + lx
        return if (idx in blocks.indices) blocks[idx] else BlockRegistry.AIR
    }

    fun setBlock(lx: Int, y: Int, lz: Int, blockId: Short) {
        if (lx !in 0..15 || lz !in 0..15 || y < minY || y > maxY) return
        val idx = (y - minY) * 256 + lz * 16 + lx
        if (idx in blocks.indices) {
            blocks[idx] = blockId
        }
    }

    fun surfaceHeightAndBlock(lx: Int, lz: Int): Pair<Int, Short> {
        for (y in maxY downTo minY) {
            val id = getBlock(lx, y, lz)
            if (id != BlockRegistry.AIR) return y to id
        }
        return minY to BlockRegistry.AIR
    }
}

data class ImportedWorld(
    val id: String,
    val name: String,
    val format: String, // "Bedrock .mcworld" or "Java Region"
    val version: String?, // null if not found in level.dat
    val gameMode: String?,
    val spawnX: Int,
    val spawnY: Int,
    val spawnZ: Int,
    val chunkCount: Int,
    val minChunkX: Int,
    val maxChunkX: Int,
    val minChunkZ: Int,
    val maxChunkZ: Int,
    val chunkCoords: List<ChunkCoord>,
    val storageDir: String,
    val iconPath: String?,
    val overviewPath: String?,
    val totalBytes: Long,
    val importedAt: Long,
    val seed: Long? = null
) {
    fun seedGenMode(): com.example.world.SeedGenMode =
        if (format.contains("Java", ignoreCase = true)) com.example.world.SeedGenMode.JAVA
        else com.example.world.SeedGenMode.MCPE
}

data class ImportProgress(
    val stage: String,
    val progress: Float,
    val detail: String
)

data class Transform3D(
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val scaleZ: Float = 1f
)

enum class PosePreset(val label: String) {
    IDLE("Standing"),
    WALKING("Walking"),
    RUNNING("Running"),
    CROUCHING("Crouch"),
    JUMPING("Jumping"),
    FIGHTING("Sword Pose"),
    HOLDING("Holding Item"),
    WAVING("Waving"),
    SITTING("Sitting"),
    CUSTOM("Custom")
}

enum class BodyPart(val label: String, val supportsBend: Boolean = false) {
    ALL("Whole"),
    HEAD("Head"),
    BODY("Stomach"),
    RIGHT_ARM("R-Arm", true),
    RIGHT_FOREARM("R-Elbow", true),
    LEFT_ARM("L-Arm", true),
    LEFT_FOREARM("L-Elbow", true),
    RIGHT_LEG("R-Leg", true),
    RIGHT_SHIN("R-Knee", true),
    LEFT_LEG("L-Leg", true),
    LEFT_SHIN("L-Knee", true)
}

data class PartTransform(
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val scaleZ: Float = 1f
)

data class PoseJoints(
    val headX: Float = 0f,
    val headY: Float = 0f,
    val headZ: Float = 0f,
    val bodyX: Float = 0f,
    val bodyY: Float = 0f,
    val bodyZ: Float = 0f,
    val leftArmX: Float = 0f,
    val leftArmY: Float = 0f,
    val leftArmZ: Float = 4f,
    val rightArmX: Float = 0f,
    val rightArmY: Float = 0f,
    val rightArmZ: Float = -4f,
    val leftLegX: Float = 0f,
    val leftLegY: Float = 0f,
    val leftLegZ: Float = 0f,
    val rightLegX: Float = 0f,
    val rightLegY: Float = 0f,
    val rightLegZ: Float = 0f,
    // Half-joint bends (elbow & knee splits)
    val leftForearmX: Float = 0f,
    val leftForearmY: Float = 0f,
    val leftForearmZ: Float = 0f,
    val rightForearmX: Float = 0f,
    val rightForearmY: Float = 0f,
    val rightForearmZ: Float = 0f,
    val leftShinX: Float = 0f,
    val leftShinY: Float = 0f,
    val leftShinZ: Float = 0f,
    val rightShinX: Float = 0f,
    val rightShinY: Float = 0f,
    val rightShinZ: Float = 0f,
    // Per-part local positions (blocks)
    val headPosX: Float = 0f, val headPosY: Float = 0f, val headPosZ: Float = 0f,
    val bodyPosX: Float = 0f, val bodyPosY: Float = 0f, val bodyPosZ: Float = 0f,
    val leftArmPosX: Float = 0f, val leftArmPosY: Float = 0f, val leftArmPosZ: Float = 0f,
    val rightArmPosX: Float = 0f, val rightArmPosY: Float = 0f, val rightArmPosZ: Float = 0f,
    val leftLegPosX: Float = 0f, val leftLegPosY: Float = 0f, val leftLegPosZ: Float = 0f,
    val rightLegPosX: Float = 0f, val rightLegPosY: Float = 0f, val rightLegPosZ: Float = 0f,
    // Per-part local scales
    val headScaleX: Float = 1f, val headScaleY: Float = 1f, val headScaleZ: Float = 1f,
    val bodyScaleX: Float = 1f, val bodyScaleY: Float = 1f, val bodyScaleZ: Float = 1f,
    val leftArmScaleX: Float = 1f, val leftArmScaleY: Float = 1f, val leftArmScaleZ: Float = 1f,
    val rightArmScaleX: Float = 1f, val rightArmScaleY: Float = 1f, val rightArmScaleZ: Float = 1f,
    val leftLegScaleX: Float = 1f, val leftLegScaleY: Float = 1f, val leftLegScaleZ: Float = 1f,
    val rightLegScaleX: Float = 1f, val rightLegScaleY: Float = 1f, val rightLegScaleZ: Float = 1f
) {
    fun getPartTransform(part: BodyPart): PartTransform = when (part) {
        BodyPart.HEAD -> PartTransform(headPosX, headPosY, headPosZ, headX, headY, headZ, headScaleX, headScaleY, headScaleZ)
        BodyPart.BODY -> PartTransform(bodyPosX, bodyPosY, bodyPosZ, bodyX, bodyY, bodyZ, bodyScaleX, bodyScaleY, bodyScaleZ)
        BodyPart.LEFT_ARM -> PartTransform(leftArmPosX, leftArmPosY, leftArmPosZ, leftArmX, leftArmY, leftArmZ, leftArmScaleX, leftArmScaleY, leftArmScaleZ)
        BodyPart.RIGHT_ARM -> PartTransform(rightArmPosX, rightArmPosY, rightArmPosZ, rightArmX, rightArmY, rightArmZ, rightArmScaleX, rightArmScaleY, rightArmScaleZ)
        BodyPart.LEFT_LEG -> PartTransform(leftLegPosX, leftLegPosY, leftLegPosZ, leftLegX, leftLegY, leftLegZ, leftLegScaleX, leftLegScaleY, leftLegScaleZ)
        BodyPart.RIGHT_LEG -> PartTransform(rightLegPosX, rightLegPosY, rightLegPosZ, rightLegX, rightLegY, rightLegZ, rightLegScaleX, rightLegScaleY, rightLegScaleZ)
        BodyPart.LEFT_FOREARM -> PartTransform(rotX = leftForearmX, rotY = leftForearmY, rotZ = leftForearmZ)
        BodyPart.RIGHT_FOREARM -> PartTransform(rotX = rightForearmX, rotY = rightForearmY, rotZ = rightForearmZ)
        BodyPart.LEFT_SHIN -> PartTransform(rotX = leftShinX, rotY = leftShinY, rotZ = leftShinZ)
        BodyPart.RIGHT_SHIN -> PartTransform(rotX = rightShinX, rotY = rightShinY, rotZ = rightShinZ)
        BodyPart.ALL -> PartTransform()
    }

    fun withPartTransform(part: BodyPart, t: PartTransform): PoseJoints = when (part) {
        BodyPart.HEAD -> copy(
            headPosX = t.posX, headPosY = t.posY, headPosZ = t.posZ,
            headX = t.rotX, headY = t.rotY, headZ = t.rotZ,
            headScaleX = t.scaleX, headScaleY = t.scaleY, headScaleZ = t.scaleZ
        )
        BodyPart.BODY -> copy(
            bodyPosX = t.posX, bodyPosY = t.posY, bodyPosZ = t.posZ,
            bodyX = t.rotX, bodyY = t.rotY, bodyZ = t.rotZ,
            bodyScaleX = t.scaleX, bodyScaleY = t.scaleY, bodyScaleZ = t.scaleZ
        )
        BodyPart.LEFT_ARM -> copy(
            leftArmPosX = t.posX, leftArmPosY = t.posY, leftArmPosZ = t.posZ,
            leftArmX = t.rotX, leftArmY = t.rotY, leftArmZ = t.rotZ,
            leftArmScaleX = t.scaleX, leftArmScaleY = t.scaleY, leftArmScaleZ = t.scaleZ
        )
        BodyPart.RIGHT_ARM -> copy(
            rightArmPosX = t.posX, rightArmPosY = t.posY, rightArmPosZ = t.posZ,
            rightArmX = t.rotX, rightArmY = t.rotY, rightArmZ = t.rotZ,
            rightArmScaleX = t.scaleX, rightArmScaleY = t.scaleY, rightArmScaleZ = t.scaleZ
        )
        BodyPart.LEFT_LEG -> copy(
            leftLegPosX = t.posX, leftLegPosY = t.posY, leftLegPosZ = t.posZ,
            leftLegX = t.rotX, leftLegY = t.rotY, leftLegZ = t.rotZ,
            leftLegScaleX = t.scaleX, leftLegScaleY = t.scaleY, leftLegScaleZ = t.scaleZ
        )
        BodyPart.RIGHT_LEG -> copy(
            rightLegPosX = t.posX, rightLegPosY = t.posY, rightLegPosZ = t.posZ,
            rightLegX = t.rotX, rightLegY = t.rotY, rightLegZ = t.rotZ,
            rightLegScaleX = t.scaleX, rightLegScaleY = t.scaleY, rightLegScaleZ = t.scaleZ
        )
        BodyPart.LEFT_FOREARM -> copy(leftForearmX = t.rotX, leftForearmY = t.rotY, leftForearmZ = t.rotZ)
        BodyPart.RIGHT_FOREARM -> copy(rightForearmX = t.rotX, rightForearmY = t.rotY, rightForearmZ = t.rotZ)
        BodyPart.LEFT_SHIN -> copy(leftShinX = t.rotX, leftShinY = t.rotY, leftShinZ = t.rotZ)
        BodyPart.RIGHT_SHIN -> copy(rightShinX = t.rotX, rightShinY = t.rotY, rightShinZ = t.rotZ)
        BodyPart.ALL -> this
    }

    companion object {
        fun fromPreset(preset: PosePreset, phase: Float = 0.25f): PoseJoints = when (preset) {
            PosePreset.IDLE -> PoseJoints()
            PosePreset.WALKING -> {
                val s = kotlin.math.sin(phase * 2.0 * kotlin.math.PI).toFloat()
                PoseJoints(
                    headY = -8f,
                    leftArmX = -32f * s,
                    rightArmX = 32f * s,
                    leftForearmX = if (s > 0f) -22f * s else -8f,
                    rightForearmX = if (s < 0f) 22f * s else -10f,
                    leftLegX = 30f * s,
                    rightLegX = -30f * s,
                    leftShinX = if (s < 0f) 28f else 6f,
                    rightShinX = if (s > 0f) 28f else 6f
                )
            }
            PosePreset.RUNNING -> {
                val s = kotlin.math.sin(phase * 2.0 * kotlin.math.PI).toFloat()
                PoseJoints(
                    headX = 10f,
                    bodyX = 14f,
                    leftArmX = -65f * s,
                    rightArmX = 65f * s,
                    leftForearmX = -48f,
                    rightForearmX = -48f,
                    leftLegX = 58f * s,
                    rightLegX = -58f * s,
                    leftShinX = 36f,
                    rightShinX = 48f
                )
            }
            PosePreset.JUMPING -> PoseJoints(
                headX = -12f,
                bodyX = 6f,
                leftArmX = -125f,
                leftArmZ = 18f,
                rightArmX = -110f,
                rightArmZ = -18f,
                leftForearmX = -28f,
                rightForearmX = -32f,
                leftLegX = -36f,
                leftShinX = 55f,
                rightLegX = 28f,
                rightShinX = 32f
            )
            PosePreset.FIGHTING -> PoseJoints(
                headY = 14f,
                bodyY = -12f,
                leftArmX = -45f,
                leftArmZ = 22f,
                leftForearmX = -45f,
                rightArmX = -92f,
                rightArmY = -16f,
                rightForearmX = -26f,
                leftLegX = -18f,
                leftShinX = 22f,
                rightLegX = 22f,
                rightShinX = 16f
            )
            PosePreset.HOLDING -> PoseJoints(
                headY = 6f,
                leftArmX = -12f,
                leftArmZ = 8f,
                rightArmX = -60f,
                rightArmY = -12f,
                rightForearmX = -28f
            )
            PosePreset.CROUCHING -> PoseJoints(
                headX = 12f,
                bodyX = 24f,
                leftArmX = -28f,
                leftArmZ = 10f,
                rightArmX = -28f,
                rightArmZ = -10f,
                leftForearmX = -24f,
                rightForearmX = -24f,
                leftLegX = -46f,
                leftShinX = 52f,
                rightLegX = -46f,
                rightShinX = 52f
            )
            PosePreset.WAVING -> PoseJoints(
                headY = -10f,
                headZ = 6f,
                rightArmX = -145f,
                rightArmZ = -22f,
                rightForearmX = -18f,
                leftArmZ = 8f
            )
            PosePreset.SITTING -> PoseJoints(
                headX = 4f,
                leftArmX = -25f,
                leftForearmX = -20f,
                rightArmX = -25f,
                rightForearmX = -20f,
                leftLegX = -86f,
                leftLegY = 8f,
                leftShinX = 84f,
                rightLegX = -86f,
                rightLegY = -8f,
                rightShinX = 84f
            )
            PosePreset.CUSTOM -> PoseJoints()
        }
    }
}

enum class SceneObjectType(val label: String) {
    BLOCK("Blocks"),
    CHARACTER("Players"),
    MOB("Mobs"),
    ITEM("Items"),
    PROP("Others"),
    LIGHT("Lights"),
    CUSTOM_MODEL("3D Models")
}

enum class MobType(val label: String, val primaryColor: Int, val accentColor: Int) {
    CREEPER("Creeper", 0xFF3FA836.toInt(), 0xFF172214.toInt()),
    ZOMBIE("Zombie", 0xFF4F7A47.toInt(), 0xFF2E6B88.toInt()),
    SKELETON("Skeleton", 0xFFD2D2D2.toInt(), 0xFF474747.toInt()),
    ENDERMAN("Enderman", 0xFF17171B.toInt(), 0xFFD654FF.toInt()),
    SPIDER("Spider", 0xFF332D2B.toInt(), 0xFFD92626.toInt()),
    PIG("Pig", 0xFFF09CA3.toInt(), 0xFFDB747C.toInt()),
    COW("Cow", 0xFF4A372B.toInt(), 0xFFDCDCDC.toInt()),
    SHEEP("Sheep", 0xFFECECEC.toInt(), 0xFFD9B29C.toInt()),
    CHICKEN("Chicken", 0xFFF2F2F2.toInt(), 0xFFE3A832.toInt()),
    VILLAGER("Villager", 0xFF7B5038.toInt(), 0xFF568B46.toInt()),
    IRON_GOLEM("Iron Golem", 0xFFD1CCC6.toInt(), 0xFF4B7743.toInt())
}

enum class ItemType(val label: String, val primaryColor: Int, val handleColor: Int) {
    DIAMOND_SWORD("Diamond Sword", 0xFF4EEAE0.toInt(), 0xFF6B4828.toInt()),
    IRON_SWORD("Iron Sword", 0xFFDCDCDC.toInt(), 0xFF6B4828.toInt()),
    NETHERITE_SWORD("Netherite Sword", 0xFF4A4248.toInt(), 0xFF332620.toInt()),
    DIAMOND_PICKAXE("Diamond Pickaxe", 0xFF4EEAE0.toInt(), 0xFF6B4828.toInt()),
    IRON_AXE("Iron Axe", 0xFFDCDCDC.toInt(), 0xFF6B4828.toInt()),
    WOODEN_SHOVEL("Wooden Shovel", 0xFFB8925A.toInt(), 0xFF6B4828.toInt()),
    BOW("Bow", 0xFF8C5D34.toInt(), 0xFFDADADA.toInt()),
    SHIELD("Shield", 0xFF9C7242.toInt(), 0xFF6E7780.toInt()),
    GOLDEN_APPLE("Golden Apple", 0xFFF6D03E.toInt(), 0xFF624222.toInt()),
    TORCH("Torch", 0xFFFFCA45.toInt(), 0xFF6B4828.toInt()),
    TOTEM("Totem of Undying", 0xFFF2C641.toInt(), 0xFF3FD968.toInt())
}

enum class PropType(val label: String, val primaryColor: Int) {
    ARMOR_STAND("Armor Stand", 0xFFB48C56.toInt()),
    CHEST("Chest", 0xFF9D6E33.toInt()),
    OAK_DOOR("Oak Door", 0xFF8E6738.toInt()),
    LANTERN("Lantern", 0xFFFFC14D.toInt()),
    CAMPFIRE("Campfire", 0xFFFF6D2E.toInt()),
    BANNER("Banner", 0xFFE5EAE7.toInt())
}

data class SceneObject(
    val id: String,
    val name: String,
    val type: SceneObjectType,
    val subType: String, // BlockId / SkinId / MobType / ItemType / PropType / Light / ModelName
    val transform: Transform3D = Transform3D(),
    val skinId: String = "steve",
    val slimModel: Boolean = false,
    val posePreset: PosePreset = PosePreset.IDLE,
    val pose: PoseJoints = PoseJoints(),
    val heldItem: ItemType? = null,
    val animationPlaying: Boolean = false,
    val animationPhase: Float = 0f,
    val showOuterLayer: Boolean = true,
    val lightPower: Float = 10f,
    val lightColorArgb: Int = 0xFFFFE599.toInt(),
    val customModelPath: String? = null,
    val hiddenParts: Set<String> = emptySet()
)

enum class TransformTool(val label: String) {
    SELECT("Orbit"),
    MOVE("Move"),
    ROTATE("Rotate"),
    SCALE("Scale")
}

enum class WorldEditTool(val label: String) {
    SELECT("Select"),
    REMOVE("Remove"),
    ADD("Add"),
    FILL("Fill"),
    REPLACE("Replace"),
    PAINT("Paint"),
    COPY_PASTE("Copy")
}

data class BlockEdit(
    val worldX: Int,
    val worldY: Int,
    val worldZ: Int,
    val previousBlockId: Short,
    val newBlockId: Short
)

data class WorldEditAction(
    val edits: List<BlockEdit>
)

enum class LightingPreset(val label: String) {
    CINEMATIC("Cinematic"),
    BRIGHT_DAY("Bright Day"),
    SUNSET("Sunset"),
    NIGHT("Night"),
    DRAMATIC("Dramatic"),
    SOFT_STUDIO("Soft Studio")
}

enum class WeatherMode(val label: String) {
    CLEAR("Clear"),
    MIST("Mist"),
    RAIN("Rain"),
    THUNDERSTORM("Thunderstorm")
}

data class LightingSettings(
    val preset: LightingPreset = LightingPreset.BRIGHT_DAY,
    val sunAzimuth: Float = 42f,
    val sunElevation: Float = 54f,
    val sunIntensity: Float = 1.1f,
    val ambientIntensity: Float = 0.42f,
    val shadowEnabled: Boolean = true,
    val shadowSoftness: Float = 0.55f,
    val brightness: Float = 1.0f,
    val contrast: Float = 1.06f,
    val fogDensity: Float = 0.14f,
    val weather: WeatherMode = WeatherMode.CLEAR
) {
    companion object {
        fun fromPreset(preset: LightingPreset): LightingSettings = when (preset) {
            LightingPreset.CINEMATIC -> LightingSettings(
                preset = preset, sunAzimuth = 35f, sunElevation = 38f, sunIntensity = 1.25f,
                ambientIntensity = 0.34f, shadowEnabled = true, shadowSoftness = 0.7f,
                brightness = 1.02f, contrast = 1.15f, fogDensity = 0.22f
            )
            LightingPreset.BRIGHT_DAY -> LightingSettings(
                preset = preset, sunAzimuth = 45f, sunElevation = 62f, sunIntensity = 1.15f,
                ambientIntensity = 0.48f, shadowEnabled = true, shadowSoftness = 0.45f,
                brightness = 1.05f, contrast = 1.05f, fogDensity = 0.10f
            )
            LightingPreset.SUNSET -> LightingSettings(
                preset = preset, sunAzimuth = 125f, sunElevation = 16f, sunIntensity = 1.2f,
                ambientIntensity = 0.36f, shadowEnabled = true, shadowSoftness = 0.8f,
                brightness = 0.96f, contrast = 1.12f, fogDensity = 0.30f
            )
            LightingPreset.NIGHT -> LightingSettings(
                preset = preset, sunAzimuth = 220f, sunElevation = 40f, sunIntensity = 0.42f,
                ambientIntensity = 0.22f, shadowEnabled = true, shadowSoftness = 0.75f,
                brightness = 0.85f, contrast = 1.18f, fogDensity = 0.35f
            )
            LightingPreset.DRAMATIC -> LightingSettings(
                preset = preset, sunAzimuth = 70f, sunElevation = 24f, sunIntensity = 1.45f,
                ambientIntensity = 0.20f, shadowEnabled = true, shadowSoftness = 0.35f,
                brightness = 0.98f, contrast = 1.24f, fogDensity = 0.26f
            )
            LightingPreset.SOFT_STUDIO -> LightingSettings(
                preset = preset, sunAzimuth = 30f, sunElevation = 68f, sunIntensity = 0.90f,
                ambientIntensity = 0.64f, shadowEnabled = true, shadowSoftness = 0.95f,
                brightness = 1.08f, contrast = 0.98f, fogDensity = 0.04f
            )
        }
    }
}

enum class CompositionGuide(val label: String) {
    NONE("None"),
    RULE_OF_THIRDS("Rule of Thirds"),
    CENTER("Center Cross"),
    SAFE_AREA("Safe Area")
}

data class CameraSettings(
    val targetX: Float = 0f,
    val targetY: Float = 4f,
    val targetZ: Float = 0f,
    val yaw: Float = 42f,
    val pitch: Float = 28f,
    val distance: Float = 36f,
    val fov: Float = 48f,
    val orthographic: Boolean = false,
    val dofEnabled: Boolean = false,
    val dofFocusDistance: Float = 32f,
    val guide: CompositionGuide = CompositionGuide.NONE
)

enum class TextFontStyle(val label: String) {
    BOLD_DISPLAY("Display Bold"),
    BLOCK_IMPACT("Block Impact"),
    MONO_TECH("Mono Tech")
}

data class TextOverlayItem(
    val id: String,
    val text: String,
    val xNorm: Float = 0.5f,
    val yNorm: Float = 0.16f,
    val fontSizeSp: Float = 36f,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val outlineArgb: Int = 0xFF0A0D0C.toInt(),
    val shadowEnabled: Boolean = true,
    val rotationDeg: Float = 0f,
    val fontStyle: TextFontStyle = TextFontStyle.BLOCK_IMPACT,
    val extruded3D: Boolean = true
)

enum class GraphicKind(val label: String) {
    ARROW("Arrow"),
    CIRCLE("Circle"),
    HIGHLIGHT("Glow Badge"),
    BORDER("Frame Border"),
    STICKER("Star Burst")
}

data class GraphicOverlayItem(
    val id: String,
    val kind: GraphicKind,
    val xNorm: Float = 0.5f,
    val yNorm: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val colorArgb: Int = 0xFF2EE66B.toInt()
)

enum class ExportFormat(val label: String, val ext: String) {
    PNG("PNG", "png"),
    JPG("JPG", "jpg")
}

data class ExportSettings(
    val width: Int = 1280,
    val height: Int = 720,
    val format: ExportFormat = ExportFormat.PNG,
    val quality: Int = 95
)

data class ThumbnailProject(
    val id: String,
    val name: String,
    val worldId: String,
    val worldName: String,
    val selectedChunks: List<ChunkCoord>,
    val sceneObjects: List<SceneObject> = emptyList(),
    val blockOverrides: Map<String, Short> = emptyMap(), // "x,y,z" -> blockId
    val lighting: LightingSettings = LightingSettings(),
    val camera: CameraSettings = CameraSettings(),
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val graphicOverlays: List<GraphicOverlayItem> = emptyList(),
    val exportSettings: ExportSettings = ExportSettings(),
    val templateName: String? = null,
    val previewPath: String? = null,
    val isFavorite: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val worldOriginX: Float? = null,
    val worldOriginY: Float? = null,
    val worldOriginZ: Float? = null
)

data class SkinAsset(
    val id: String,
    val name: String,
    val filePath: String,
    val isSlim: Boolean = false,
    val isFavorite: Boolean = false,
    val isBuiltIn: Boolean = false
)

data class ThumbnailTemplate(
    val id: String,
    val name: String,
    val subtitle: String,
    val lighting: LightingPreset,
    val cameraYaw: Float,
    val cameraPitch: Float,
    val sampleHeadline: String,
    val accentArgb: Int
)
