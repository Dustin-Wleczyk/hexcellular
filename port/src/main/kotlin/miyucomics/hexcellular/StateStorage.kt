package miyucomics.hexcellular

import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.iota.NullIota
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import org.slf4j.LoggerFactory
import java.io.IOException
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.resources.RegistryOps
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType

class StateStorage : SavedData() {
    val properties: HashMap<String, CompoundTag> = HashMap()
    private var importedLegacy = false
    private var checkedLegacy = false

    private fun importLegacy(server: MinecraftServer) {
        if (checkedLegacy || importedLegacy) return
        checkedLegacy = true
        try {
            val entries = LegacyProperties.read(server) ?: return
            val ops = RegistryOps.create(NbtOps.INSTANCE, server.overworld().registryAccess())
            var preserved = 0
            entries.forEach { (name, original) ->
                if (!properties.containsKey(name)) {
                    val converted = LegacyProperties.decode(original)?.let { iota ->
                        IotaType.TYPED_CODEC.encodeStart(ops, iota).result().orElse(null) as? CompoundTag
                    }
                    if (converted == null) preserved++
                    properties[name] = converted ?: original
                }
            }
            importedLegacy = true
            setDirty()
            LOGGER.info("Imported legacy Hexcellular properties ({} unconverted payloads retained)", preserved)
        } catch (failure: IOException) {
            LOGGER.warn("Could not read legacy Hexcellular properties", failure)
        } catch (failure: IllegalArgumentException) {
            LOGGER.warn("Could not read legacy Hexcellular properties", failure)
        }
    }

    companion object {
        private val LOGGER = LoggerFactory.getLogger(StateStorage::class.java)
        private val ENTRIES = Codec.unboundedMap(Codec.STRING, CompoundTag.CODEC)
        private val FLAT_CODEC = ENTRIES.xmap(
            { entries -> StateStorage().also { it.properties.putAll(entries) } }, { it.properties })
        private val MARKED_CODEC: Codec<StateStorage> = RecordCodecBuilder.create { builder ->
            builder.group(ENTRIES.fieldOf("properties").forGetter { it.properties },
                Codec.BOOL.fieldOf("imported_legacy").forGetter { it.importedLegacy })
                .apply(builder) { entries, imported ->
                    StateStorage().also {
                        it.properties.putAll(entries)
                        it.importedLegacy = imported
                    }
                }
        }
        val CODEC: Codec<StateStorage> = Codec.withAlternative(MARKED_CODEC, FLAT_CODEC)
        val TYPE = SavedDataType(HexcellularMain.id("properties"), { _: ServerLevel? -> StateStorage() }, { _: ServerLevel? -> CODEC })
        fun getServerState(server: MinecraftServer): StateStorage =
            server.overworld().dataStorage.computeIfAbsent(TYPE).also { it.importLegacy(server) }
        fun listProperties(world: ServerLevel) = getServerState(world.server).properties.keys.toList()
        fun setProperty(world: ServerLevel, name: String, iota: Iota) {
            val ops = RegistryOps.create(NbtOps.INSTANCE, world.registryAccess())
            val encoded = IotaType.TYPED_CODEC.encodeStart(ops, iota).orThrow as CompoundTag
            getServerState(world.server).also { it.properties[name] = encoded; it.setDirty() }
        }
        fun removeProperty(world: ServerLevel, name: String) {
            getServerState(world.server).also { it.properties.remove(name); it.setDirty() }
        }
        fun getProperty(world: ServerLevel, name: String): Iota {
            val state = getServerState(world.server)
            val tag = state.properties[name] ?: return NullIota()
            val ops = RegistryOps.create(NbtOps.INSTANCE, world.registryAccess())
            if (LegacyProperties.isLegacy(tag)) {
                // Earlier versions retained unknown envelopes after setting the import marker.
                val value = LegacyProperties.decode(tag)
                val encoded = value?.let { IotaType.TYPED_CODEC.encodeStart(ops, it).result().orElse(null) as? CompoundTag }
                if (value != null && encoded != null) {
                    state.properties[name] = encoded
                    state.setDirty()
                    return value
                }
            }
            return IotaType.TYPED_CODEC.parse(ops, tag).orThrow
        }
    }
}
