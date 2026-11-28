package miyucomics.hexcellular

import at.petrak.hexcasting.api.HexRegistries
import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import miyucomics.hexcellular.action.*
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister

object HexcellularActions {
    private val actions = DeferredRegister.create(HexRegistries.ACTION, HexcellularMain.MOD_ID)
    init {
        register("create_property", "aawe", OpCreateProperty)
        register("observe_property", "aawd", OpObserveProperty)
        register("set_property", "aawq", OpSetProperty)
        register("readonly_property", "aawa", OpReadonlyProperty)
    }
    fun init(bus: IEventBus) = actions.register(bus)
    private fun register(name: String, signature: String, action: Action) {
        actions.register(name) { -> ActionRegistryEntry(HexPattern.fromAngleString(signature, HexDir.SOUTH_WEST), action) }
    }
}
