package miyucomics.hexcellular

import at.petrak.hexcasting.api.casting.iota.BooleanIota
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.GarbageIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.iota.PatternIota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes
import net.minecraft.nbt.ByteArrayTag
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.LongArrayTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.storage.LevelResource
import net.minecraft.world.phys.Vec3
import java.nio.file.Files

internal object LegacyProperties {
    fun read(server: MinecraftServer): Map<String, CompoundTag>? {
        val file = server.getWorldPath(LevelResource.ROOT).resolve("data/hexcellular.dat")
        if (Files.notExists(file)) return null
        val payload = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("data")
            .orElseThrow { IllegalArgumentException("Missing hexcellular data compound") }
        return payload.keySet().associateWith { key ->
            payload.getCompound(key).orElseThrow { IllegalArgumentException("Invalid legacy property payload for $key") }
        }
    }

    fun isLegacy(tag: CompoundTag) = tag.contains("hexcasting:type")

    fun decode(tag: CompoundTag): Iota? = Decoder().decode(tag, 0)

    private class Decoder {
        private var visited = 0

        fun decode(tag: CompoundTag, depth: Int): Iota? {
            if (++visited >= HexIotaTypes.MAX_SERIALIZATION_TOTAL || depth >= HexIotaTypes.MAX_SERIALIZATION_DEPTH) return null
            val content = tag.get("hexcasting:data") ?: return null
            return when (tag.getStringOr("hexcasting:type", "")) {
                "hexcasting:null" -> NullIota()
                "hexcasting:garbage" -> GarbageIota()
                "hexcasting:double" -> content.asDouble().map(::DoubleIota).orElse(null)
                "hexcasting:boolean" -> content.asBoolean().map(::BooleanIota).orElse(null)
                "hexcasting:vec3" -> vector(content)?.let(::Vec3Iota)
                "hexcasting:pattern" -> pattern(content as? CompoundTag ?: return null)
                "hexcellular:property" -> {
                    val reference = content as? CompoundTag ?: return null
                    val name = reference.getString("name").orElse(null) ?: return null
                    PropertyIota(name, reference.getBooleanOr("readonly", false))
                }
                "hexcasting:list" -> {
                    val list = content as? ListTag ?: return null
                    val values = ArrayList<Iota>()
                    for (member in list) {
                        values.add(decode(member as? CompoundTag ?: return null, depth + 1) ?: return null)
                    }
                    ListIota(values)
                }
                else -> null
            }
        }
    }

    private fun vector(payload: net.minecraft.nbt.Tag): Vec3? {
        val values = when (payload) {
            is LongArrayTag -> payload.asLongArray.takeIf { it.size == 3 }?.map(Double::fromBits)
            is CompoundTag -> listOf("x", "y", "z").map { payload.getDouble(it).orElse(null) ?: return null }
            else -> null
        } ?: return null
        if (values.any { !it.isFinite() }) return null
        return Vec3(values[0], values[1], values[2])
    }

    private fun pattern(payload: CompoundTag): PatternIota? {
        val start = HexDir.entries.getOrNull(payload.getIntOr("start_dir", -1)) ?: return null
        val angles = (payload.get("angles") as? ByteArrayTag)?.asByteArray ?: return null
        if (angles.size > HexIotaTypes.MAX_SERIALIZATION_TOTAL) return null
        val signature = buildString {
            for (angle in angles) append("wedsaq".getOrNull(angle.toInt()) ?: return null)
        }
        return PatternIota(HexPattern.fromAngleString(signature, start, false))
    }

}
