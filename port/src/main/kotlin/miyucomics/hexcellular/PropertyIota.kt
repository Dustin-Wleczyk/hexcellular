package miyucomics.hexcellular

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.ChatFormatting
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.StreamCodec

class PropertyIota(val name: String, val readonly: Boolean = false) : Iota({ TYPE }) {
    override fun isTruthy(env: CastingEnvironment?) = true
    override fun toleratesOther(that: Iota) = that is PropertyIota && name == that.name && readonly == that.readonly
    override fun display(): Component = Component.literal(name).withStyle(ChatFormatting.GREEN)
        .apply { if (readonly) withStyle(ChatFormatting.BOLD) }
    override fun hashCode() = 31 * name.hashCode() + readonly.hashCode()

    companion object {
        @JvmField val TYPE: IotaType<PropertyIota> = object : IotaType<PropertyIota>() {
            private val dataCodec: MapCodec<PropertyIota> = RecordCodecBuilder.mapCodec { i ->
                i.group(Codec.STRING.fieldOf("name").forGetter(PropertyIota::name),
                    Codec.BOOL.optionalFieldOf("readonly", false).forGetter(PropertyIota::readonly))
                    .apply(i, ::PropertyIota)
            }
            override fun codec() = dataCodec
            override fun streamCodec(): StreamCodec<RegistryFriendlyByteBuf, PropertyIota> = object : StreamCodec<RegistryFriendlyByteBuf, PropertyIota> {
                override fun decode(buf: RegistryFriendlyByteBuf) = PropertyIota(buf.readUtf(), buf.readBoolean())
                override fun encode(buf: RegistryFriendlyByteBuf, value: PropertyIota) { buf.writeUtf(value.name); buf.writeBoolean(value.readonly) }
            }
            override fun color() = -0x591c5f
        }
    }
}

fun List<Iota>.getProperty(idx: Int, argc: Int): String {
    val x = getOrElse(idx) { throw MishapNotEnoughArgs(idx + 1, size) }
    if (x is PropertyIota) return x.name
    throw MishapInvalidIota.ofType(x, if (argc == 0) idx else argc - (idx + 1), "property")
}
