package com.example.data

import com.example.model.CameraSettings
import com.example.model.ChunkCoord
import com.example.model.CompositionGuide
import com.example.model.ExportFormat
import com.example.model.ExportSettings
import com.example.model.GraphicKind
import com.example.model.GraphicOverlayItem
import com.example.model.ImportedWorld
import com.example.model.ItemType
import com.example.model.LightingPreset
import com.example.model.LightingSettings
import com.example.model.PoseJoints
import com.example.model.PosePreset
import com.example.model.SceneObject
import com.example.model.SceneObjectType
import com.example.model.TextFontStyle
import com.example.model.TextOverlayItem
import com.example.model.ThumbnailProject
import com.example.model.Transform3D
import com.example.model.WeatherMode
import org.json.JSONArray
import org.json.JSONObject

object ProjectSerializer {

    fun encodeChunkCoords(coords: List<ChunkCoord>): String {
        val arr = JSONArray()
        coords.forEach { c ->
            arr.put(JSONObject().put("x", c.x).put("z", c.z))
        }
        return arr.toString()
    }

    fun decodeChunkCoords(json: String): List<ChunkCoord> {
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val list = ArrayList<ChunkCoord>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(ChunkCoord(o.optInt("x"), o.optInt("z")))
        }
        return list
    }

    fun toWorldModel(e: WorldEntity): ImportedWorld = ImportedWorld(
        id = e.id,
        name = e.name,
        format = e.format,
        version = e.version,
        gameMode = e.gameMode,
        spawnX = e.spawnX,
        spawnY = e.spawnY,
        spawnZ = e.spawnZ,
        chunkCount = e.chunkCount,
        minChunkX = e.minChunkX,
        maxChunkX = e.maxChunkX,
        minChunkZ = e.minChunkZ,
        maxChunkZ = e.maxChunkZ,
        chunkCoords = decodeChunkCoords(e.chunkCoordsJson),
        storageDir = e.storageDir,
        iconPath = e.iconPath,
        overviewPath = e.overviewPath,
        totalBytes = e.totalBytes,
        importedAt = e.importedAt,
        seed = e.seed
    )

    fun toWorldEntity(w: ImportedWorld): WorldEntity = WorldEntity(
        id = w.id,
        name = w.name,
        format = w.format,
        version = w.version,
        gameMode = w.gameMode,
        spawnX = w.spawnX,
        spawnY = w.spawnY,
        spawnZ = w.spawnZ,
        chunkCount = w.chunkCount,
        minChunkX = w.minChunkX,
        maxChunkX = w.maxChunkX,
        minChunkZ = w.minChunkZ,
        maxChunkZ = w.maxChunkZ,
        chunkCoordsJson = encodeChunkCoords(w.chunkCoords),
        storageDir = w.storageDir,
        iconPath = w.iconPath,
        overviewPath = w.overviewPath,
        totalBytes = w.totalBytes,
        importedAt = w.importedAt,
        seed = w.seed
    )

    fun encodeProject(p: ThumbnailProject): String {
        val root = JSONObject()
        root.put("id", p.id)
        root.put("name", p.name)
        root.put("worldId", p.worldId)
        root.put("worldName", p.worldName)
        root.put("templateName", p.templateName)
        root.put("previewPath", p.previewPath)
        root.put("isFavorite", p.isFavorite)
        root.put("updatedAt", p.updatedAt)
        if (p.worldOriginX != null && p.worldOriginY != null && p.worldOriginZ != null) {
            root.put("wox", p.worldOriginX.toDouble())
            root.put("woy", p.worldOriginY.toDouble())
            root.put("woz", p.worldOriginZ.toDouble())
        }

        val chunksArr = JSONArray()
        p.selectedChunks.forEach { chunksArr.put(JSONObject().put("x", it.x).put("z", it.z)) }
        root.put("selectedChunks", chunksArr)

        val objArr = JSONArray()
        p.sceneObjects.forEach { o ->
            val jo = JSONObject()
                .put("id", o.id)
                .put("name", o.name)
                .put("type", o.type.name)
                .put("subType", o.subType)
                .put("skinId", o.skinId)
                .put("slimModel", o.slimModel)
                .put("showOuterLayer", o.showOuterLayer)
                .put("lightPower", o.lightPower.toDouble())
                .put("lightColorArgb", o.lightColorArgb)
                .put("customModelPath", o.customModelPath)
                .put("posePreset", o.posePreset.name)
                .put("heldItem", o.heldItem?.name)
                .put("transform", JSONObject()
                    .put("px", o.transform.posX.toDouble())
                    .put("py", o.transform.posY.toDouble())
                    .put("pz", o.transform.posZ.toDouble())
                    .put("rx", o.transform.rotX.toDouble())
                    .put("ry", o.transform.rotY.toDouble())
                    .put("rz", o.transform.rotZ.toDouble())
                    .put("sx", o.transform.scaleX.toDouble())
                    .put("sy", o.transform.scaleY.toDouble())
                    .put("sz", o.transform.scaleZ.toDouble())
                )
                .put("pose", JSONObject()
                    .put("hx", o.pose.headX.toDouble()).put("hy", o.pose.headY.toDouble()).put("hz", o.pose.headZ.toDouble())
                    .put("bx", o.pose.bodyX.toDouble()).put("by", o.pose.bodyY.toDouble()).put("bz", o.pose.bodyZ.toDouble())
                    .put("lax", o.pose.leftArmX.toDouble()).put("lay", o.pose.leftArmY.toDouble()).put("laz", o.pose.leftArmZ.toDouble())
                    .put("rax", o.pose.rightArmX.toDouble()).put("ray", o.pose.rightArmY.toDouble()).put("raz", o.pose.rightArmZ.toDouble())
                    .put("llx", o.pose.leftLegX.toDouble()).put("lly", o.pose.leftLegY.toDouble()).put("llz", o.pose.leftLegZ.toDouble())
                    .put("rlx", o.pose.rightLegX.toDouble()).put("rly", o.pose.rightLegY.toDouble()).put("rlz", o.pose.rightLegZ.toDouble())
                    .put("lfax", o.pose.leftForearmX.toDouble()).put("lfay", o.pose.leftForearmY.toDouble()).put("lfaz", o.pose.leftForearmZ.toDouble())
                    .put("rfax", o.pose.rightForearmX.toDouble()).put("rfay", o.pose.rightForearmY.toDouble()).put("rfaz", o.pose.rightForearmZ.toDouble())
                    .put("lsx", o.pose.leftShinX.toDouble()).put("lsy", o.pose.leftShinY.toDouble()).put("lsz", o.pose.leftShinZ.toDouble())
                    .put("rsx", o.pose.rightShinX.toDouble()).put("rsy", o.pose.rightShinY.toDouble()).put("rsz", o.pose.rightShinZ.toDouble())
                    .put("hpx", o.pose.headPosX.toDouble()).put("hpy", o.pose.headPosY.toDouble()).put("hpz", o.pose.headPosZ.toDouble())
                    .put("bpx", o.pose.bodyPosX.toDouble()).put("bpy", o.pose.bodyPosY.toDouble()).put("bpz", o.pose.bodyPosZ.toDouble())
                    .put("lapx", o.pose.leftArmPosX.toDouble()).put("lapy", o.pose.leftArmPosY.toDouble()).put("lapz", o.pose.leftArmPosZ.toDouble())
                    .put("rapx", o.pose.rightArmPosX.toDouble()).put("rapy", o.pose.rightArmPosY.toDouble()).put("rapz", o.pose.rightArmPosZ.toDouble())
                    .put("llpx", o.pose.leftLegPosX.toDouble()).put("llpy", o.pose.leftLegPosY.toDouble()).put("llpz", o.pose.leftLegPosZ.toDouble())
                    .put("rlpx", o.pose.rightLegPosX.toDouble()).put("rlpy", o.pose.rightLegPosY.toDouble()).put("rlpz", o.pose.rightLegPosZ.toDouble())
                    .put("hsx", o.pose.headScaleX.toDouble()).put("hsy", o.pose.headScaleY.toDouble()).put("hsz", o.pose.headScaleZ.toDouble())
                    .put("bsx", o.pose.bodyScaleX.toDouble()).put("bsy", o.pose.bodyScaleY.toDouble()).put("bsz", o.pose.bodyScaleZ.toDouble())
                    .put("lasx", o.pose.leftArmScaleX.toDouble()).put("lasy", o.pose.leftArmScaleY.toDouble()).put("lasz", o.pose.leftArmScaleZ.toDouble())
                    .put("rasx", o.pose.rightArmScaleX.toDouble()).put("rasy", o.pose.rightArmScaleY.toDouble()).put("rasz", o.pose.rightArmScaleZ.toDouble())
                    .put("llsx", o.pose.leftLegScaleX.toDouble()).put("llsy", o.pose.leftLegScaleY.toDouble()).put("llsz", o.pose.leftLegScaleZ.toDouble())
                    .put("rlsx", o.pose.rightLegScaleX.toDouble()).put("rlsy", o.pose.rightLegScaleY.toDouble()).put("rlsz", o.pose.rightLegScaleZ.toDouble())
                )
            objArr.put(jo)
        }
        root.put("sceneObjects", objArr)

        val ovObj = JSONObject()
        p.blockOverrides.forEach { (k, v) -> ovObj.put(k, v.toInt()) }
        root.put("blockOverrides", ovObj)

        root.put("lighting", JSONObject()
            .put("preset", p.lighting.preset.name)
            .put("az", p.lighting.sunAzimuth.toDouble())
            .put("el", p.lighting.sunElevation.toDouble())
            .put("sun", p.lighting.sunIntensity.toDouble())
            .put("amb", p.lighting.ambientIntensity.toDouble())
            .put("sh", p.lighting.shadowEnabled)
            .put("shSoft", p.lighting.shadowSoftness.toDouble())
            .put("br", p.lighting.brightness.toDouble())
            .put("ct", p.lighting.contrast.toDouble())
            .put("fog", p.lighting.fogDensity.toDouble())
            .put("weather", p.lighting.weather.name)
        )

        root.put("camera", JSONObject()
            .put("tx", p.camera.targetX.toDouble())
            .put("ty", p.camera.targetY.toDouble())
            .put("tz", p.camera.targetZ.toDouble())
            .put("yaw", p.camera.yaw.toDouble())
            .put("pitch", p.camera.pitch.toDouble())
            .put("dist", p.camera.distance.toDouble())
            .put("fov", p.camera.fov.toDouble())
            .put("ortho", p.camera.orthographic)
            .put("dof", p.camera.dofEnabled)
            .put("dofDist", p.camera.dofFocusDistance.toDouble())
            .put("guide", p.camera.guide.name)
        )

        val texts = JSONArray()
        p.textOverlays.forEach { t ->
            texts.put(JSONObject()
                .put("id", t.id).put("text", t.text)
                .put("x", t.xNorm.toDouble()).put("y", t.yNorm.toDouble())
                .put("size", t.fontSizeSp.toDouble()).put("col", t.colorArgb)
                .put("out", t.outlineArgb).put("sh", t.shadowEnabled)
                .put("rot", t.rotationDeg.toDouble()).put("style", t.fontStyle.name)
                .put("ext", t.extruded3D)
            )
        }
        root.put("textOverlays", texts)

        val graphics = JSONArray()
        p.graphicOverlays.forEach { g ->
            graphics.put(JSONObject()
                .put("id", g.id).put("kind", g.kind.name)
                .put("x", g.xNorm.toDouble()).put("y", g.yNorm.toDouble())
                .put("sc", g.scale.toDouble()).put("rot", g.rotationDeg.toDouble())
                .put("col", g.colorArgb)
            )
        }
        root.put("graphicOverlays", graphics)

        root.put("export", JSONObject()
            .put("w", p.exportSettings.width)
            .put("h", p.exportSettings.height)
            .put("fmt", p.exportSettings.format.name)
            .put("q", p.exportSettings.quality)
        )

        return root.toString()
    }

    fun decodeProject(e: ProjectEntity): ThumbnailProject? {
        return runCatching {
            val r = JSONObject(e.sceneJson)
            val chunks = ArrayList<ChunkCoord>()
            r.optJSONArray("selectedChunks")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    chunks.add(ChunkCoord(o.getInt("x"), o.getInt("z")))
                }
            }
            val objs = ArrayList<SceneObject>()
            r.optJSONArray("sceneObjects")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val jo = arr.getJSONObject(i)
                    val jt = jo.getJSONObject("transform")
                    val jp = jo.getJSONObject("pose")
                    objs.add(
                        SceneObject(
                            id = jo.getString("id"),
                            name = jo.getString("name"),
                            type = SceneObjectType.valueOf(jo.getString("type")),
                            subType = jo.getString("subType"),
                            skinId = jo.optString("skinId", "steve"),
                            slimModel = jo.optBoolean("slimModel", false),
                            showOuterLayer = jo.optBoolean("showOuterLayer", true),
                            lightPower = jo.optDouble("lightPower", 10.0).toFloat(),
                            lightColorArgb = jo.optInt("lightColorArgb", 0xFFFFE599.toInt()),
                            customModelPath = jo.optString("customModelPath").takeIf { it.isNotBlank() && it != "null" },
                            posePreset = runCatching { PosePreset.valueOf(jo.optString("posePreset")) }.getOrDefault(PosePreset.IDLE),
                            heldItem = jo.optString("heldItem").takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { ItemType.valueOf(it) }.getOrNull() },
                            transform = Transform3D(
                                jt.getDouble("px").toFloat(), jt.getDouble("py").toFloat(), jt.getDouble("pz").toFloat(),
                                jt.getDouble("rx").toFloat(), jt.getDouble("ry").toFloat(), jt.getDouble("rz").toFloat(),
                                jt.getDouble("sx").toFloat(), jt.getDouble("sy").toFloat(), jt.getDouble("sz").toFloat()
                            ),
                            pose = PoseJoints(
                                headX = jp.getDouble("hx").toFloat(), headY = jp.getDouble("hy").toFloat(), headZ = jp.getDouble("hz").toFloat(),
                                bodyX = jp.getDouble("bx").toFloat(), bodyY = jp.getDouble("by").toFloat(), bodyZ = jp.getDouble("bz").toFloat(),
                                leftArmX = jp.getDouble("lax").toFloat(), leftArmY = jp.getDouble("lay").toFloat(), leftArmZ = jp.getDouble("laz").toFloat(),
                                rightArmX = jp.getDouble("rax").toFloat(), rightArmY = jp.getDouble("ray").toFloat(), rightArmZ = jp.getDouble("raz").toFloat(),
                                leftLegX = jp.getDouble("llx").toFloat(), leftLegY = jp.getDouble("lly").toFloat(), leftLegZ = jp.getDouble("llz").toFloat(),
                                rightLegX = jp.getDouble("rlx").toFloat(), rightLegY = jp.getDouble("rly").toFloat(), rightLegZ = jp.getDouble("rlz").toFloat(),
                                leftForearmX = jp.optDouble("lfax", 0.0).toFloat(), leftForearmY = jp.optDouble("lfay", 0.0).toFloat(), leftForearmZ = jp.optDouble("lfaz", 0.0).toFloat(),
                                rightForearmX = jp.optDouble("rfax", 0.0).toFloat(), rightForearmY = jp.optDouble("rfay", 0.0).toFloat(), rightForearmZ = jp.optDouble("rfaz", 0.0).toFloat(),
                                leftShinX = jp.optDouble("lsx", 0.0).toFloat(), leftShinY = jp.optDouble("lsy", 0.0).toFloat(), leftShinZ = jp.optDouble("lsz", 0.0).toFloat(),
                                rightShinX = jp.optDouble("rsx", 0.0).toFloat(), rightShinY = jp.optDouble("rsy", 0.0).toFloat(), rightShinZ = jp.optDouble("rsz", 0.0).toFloat(),
                                headPosX = jp.optDouble("hpx", 0.0).toFloat(), headPosY = jp.optDouble("hpy", 0.0).toFloat(), headPosZ = jp.optDouble("hpz", 0.0).toFloat(),
                                bodyPosX = jp.optDouble("bpx", 0.0).toFloat(), bodyPosY = jp.optDouble("bpy", 0.0).toFloat(), bodyPosZ = jp.optDouble("bpz", 0.0).toFloat(),
                                leftArmPosX = jp.optDouble("lapx", 0.0).toFloat(), leftArmPosY = jp.optDouble("lapy", 0.0).toFloat(), leftArmPosZ = jp.optDouble("lapz", 0.0).toFloat(),
                                rightArmPosX = jp.optDouble("rapx", 0.0).toFloat(), rightArmPosY = jp.optDouble("rapy", 0.0).toFloat(), rightArmPosZ = jp.optDouble("rapz", 0.0).toFloat(),
                                leftLegPosX = jp.optDouble("llpx", 0.0).toFloat(), leftLegPosY = jp.optDouble("llpy", 0.0).toFloat(), leftLegPosZ = jp.optDouble("llpz", 0.0).toFloat(),
                                rightLegPosX = jp.optDouble("rlpx", 0.0).toFloat(), rightLegPosY = jp.optDouble("rlpy", 0.0).toFloat(), rightLegPosZ = jp.optDouble("rlpz", 0.0).toFloat(),
                                headScaleX = jp.optDouble("hsx", 1.0).toFloat(), headScaleY = jp.optDouble("hsy", 1.0).toFloat(), headScaleZ = jp.optDouble("hsz", 1.0).toFloat(),
                                bodyScaleX = jp.optDouble("bsx", 1.0).toFloat(), bodyScaleY = jp.optDouble("bsy", 1.0).toFloat(), bodyScaleZ = jp.optDouble("bsz", 1.0).toFloat(),
                                leftArmScaleX = jp.optDouble("lasx", 1.0).toFloat(), leftArmScaleY = jp.optDouble("lasy", 1.0).toFloat(), leftArmScaleZ = jp.optDouble("lasz", 1.0).toFloat(),
                                rightArmScaleX = jp.optDouble("rasx", 1.0).toFloat(), rightArmScaleY = jp.optDouble("rasy", 1.0).toFloat(), rightArmScaleZ = jp.optDouble("rasz", 1.0).toFloat(),
                                leftLegScaleX = jp.optDouble("llsx", 1.0).toFloat(), leftLegScaleY = jp.optDouble("llsy", 1.0).toFloat(), leftLegScaleZ = jp.optDouble("llsz", 1.0).toFloat(),
                                rightLegScaleX = jp.optDouble("rlsx", 1.0).toFloat(), rightLegScaleY = jp.optDouble("rlsy", 1.0).toFloat(), rightLegScaleZ = jp.optDouble("rlsz", 1.0).toFloat()
                            )
                        )
                    )
                }
            }
            val overrides = LinkedHashMap<String, Short>()
            r.optJSONObject("blockOverrides")?.let { ov ->
                val keys = ov.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    overrides[k] = ov.getInt(k).toShort()
                }
            }
            val jl = r.optJSONObject("lighting")
            val lighting = if (jl != null) LightingSettings(
                preset = runCatching { LightingPreset.valueOf(jl.optString("preset")) }.getOrDefault(LightingPreset.BRIGHT_DAY),
                sunAzimuth = jl.optDouble("az", 42.0).toFloat(),
                sunElevation = jl.optDouble("el", 54.0).toFloat(),
                sunIntensity = jl.optDouble("sun", 1.1).toFloat(),
                ambientIntensity = jl.optDouble("amb", 0.42).toFloat(),
                shadowEnabled = jl.optBoolean("sh", true),
                shadowSoftness = jl.optDouble("shSoft", 0.55).toFloat(),
                brightness = jl.optDouble("br", 1.0).toFloat(),
                contrast = jl.optDouble("ct", 1.06).toFloat(),
                fogDensity = jl.optDouble("fog", 0.14).toFloat(),
                weather = runCatching { WeatherMode.valueOf(jl.optString("weather")) }.getOrDefault(WeatherMode.CLEAR)
            ) else LightingSettings()

            val jc = r.optJSONObject("camera")
            val camera = if (jc != null) CameraSettings(
                targetX = jc.optDouble("tx", 0.0).toFloat(),
                targetY = jc.optDouble("ty", 4.0).toFloat(),
                targetZ = jc.optDouble("tz", 0.0).toFloat(),
                yaw = jc.optDouble("yaw", 42.0).toFloat(),
                pitch = jc.optDouble("pitch", 28.0).toFloat(),
                distance = jc.optDouble("dist", 36.0).toFloat(),
                fov = jc.optDouble("fov", 48.0).toFloat(),
                orthographic = jc.optBoolean("ortho", false),
                dofEnabled = jc.optBoolean("dof", false),
                dofFocusDistance = jc.optDouble("dofDist", 32.0).toFloat(),
                guide = runCatching { CompositionGuide.valueOf(jc.optString("guide")) }.getOrDefault(CompositionGuide.NONE)
            ) else CameraSettings()

            val texts = ArrayList<TextOverlayItem>()
            r.optJSONArray("textOverlays")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    texts.add(TextOverlayItem(
                        id = o.getString("id"), text = o.getString("text"),
                        xNorm = o.getDouble("x").toFloat(), yNorm = o.getDouble("y").toFloat(),
                        fontSizeSp = o.getDouble("size").toFloat(), colorArgb = o.getInt("col"),
                        outlineArgb = o.getInt("out"), shadowEnabled = o.getBoolean("sh"),
                        rotationDeg = o.getDouble("rot").toFloat(),
                        fontStyle = runCatching { TextFontStyle.valueOf(o.optString("style")) }.getOrDefault(TextFontStyle.BLOCK_IMPACT),
                        extruded3D = o.optBoolean("ext", true)
                    ))
                }
            }

            val graphics = ArrayList<GraphicOverlayItem>()
            r.optJSONArray("graphicOverlays")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    graphics.add(GraphicOverlayItem(
                        id = o.getString("id"),
                        kind = runCatching { GraphicKind.valueOf(o.getString("kind")) }.getOrDefault(GraphicKind.ARROW),
                        xNorm = o.getDouble("x").toFloat(), yNorm = o.getDouble("y").toFloat(),
                        scale = o.getDouble("sc").toFloat(), rotationDeg = o.getDouble("rot").toFloat(),
                        colorArgb = o.getInt("col")
                    ))
                }
            }

            val je = r.optJSONObject("export")
            val exp = if (je != null) ExportSettings(
                width = je.optInt("w", 1280),
                height = je.optInt("h", 720),
                format = runCatching { ExportFormat.valueOf(je.optString("fmt")) }.getOrDefault(ExportFormat.PNG),
                quality = je.optInt("q", 95)
            ) else ExportSettings()

            ThumbnailProject(
                id = e.id,
                name = e.name,
                worldId = e.worldId,
                worldName = e.worldName,
                selectedChunks = chunks,
                sceneObjects = objs,
                blockOverrides = overrides,
                lighting = lighting,
                camera = camera,
                textOverlays = texts,
                graphicOverlays = graphics,
                exportSettings = exp,
                templateName = r.optString("templateName").takeIf { it.isNotBlank() && it != "null" },
                previewPath = e.previewPath,
                isFavorite = e.isFavorite,
                updatedAt = e.updatedAt,
                worldOriginX = if (r.has("wox")) r.optDouble("wox").toFloat() else null,
                worldOriginY = if (r.has("woy")) r.optDouble("woy").toFloat() else null,
                worldOriginZ = if (r.has("woz")) r.optDouble("woz").toFloat() else null
            )
        }.getOrNull()
    }
}
