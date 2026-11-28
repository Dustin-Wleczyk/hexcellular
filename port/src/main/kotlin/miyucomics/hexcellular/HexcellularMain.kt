package miyucomics.hexcellular

import at.petrak.hexcasting.api.HexRegistries
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.common.lib.HexItems
import at.petrak.hexcasting.api.HexAPI
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.Commands
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.ItemStack
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.RegisterCommandsEvent
import net.neoforged.neoforge.registries.DeferredRegister

@Mod(HexcellularMain.MOD_ID)
class HexcellularMain(bus: IEventBus) {
    init {
        HexcellularActions.init(bus)
        val types = DeferredRegister.create(HexRegistries.IOTA_TYPE, MOD_ID)
        types.register("property") { -> PropertyIota.TYPE }
        types.register(bus)
        NeoForge.EVENT_BUS.addListener(::registerCommands)
    }
    private fun registerCommands(event: RegisterCommandsEvent) {
        event.dispatcher.register(Commands.literal("hexcellular")
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(createPropertySubcommand("giveProperty") { context, world, property ->
                val stack = ItemStack(HexItems.THOUGHT_KNOT.get())
                HexAPI.instance().findIotaHolder(stack)?.writeIota(PropertyIota(property), false)
                if (!context.source.playerOrException.inventory.add(stack)) context.source.playerOrException.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY)
                context.source.sendSuccess({ Component.translatable("hexcellular.property.given", property, context.source.playerOrException.name) }, false)
                if (!StateStorage.listProperties(world).contains(property)) StateStorage.setProperty(world, property, NullIota())
                1
            })
            .then(createPropertySubcommand("removeProperty") { context, world, property ->
                StateStorage.removeProperty(world, property)
                context.source.sendSuccess({ Component.translatable("hexcellular.property.removed", property) }, false)
                1
            }))
    }
    fun createPropertySubcommand(name: String, method: (CommandContext<CommandSourceStack>, ServerLevel, String) -> Int): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(name).then(Commands.argument("property", StringArgumentType.word()).suggests { context, builder ->
            SharedSuggestionProvider.suggest(StateStorage.listProperties(context.source.level), builder)
        }.executes { method(it, it.source.level, StringArgumentType.getString(it, "property")) })
    companion object {
        const val MOD_ID = "hexcellular"
        fun id(string: String): Identifier = Identifier.fromNamespaceAndPath(MOD_ID, string)
    }
}
