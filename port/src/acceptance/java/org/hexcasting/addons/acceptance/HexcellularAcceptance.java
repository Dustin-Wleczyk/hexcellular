package org.hexcasting.addons.acceptance;

import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.*;
import at.petrak.hexcasting.api.casting.iota.*;
import at.petrak.hexcasting.api.casting.math.*;
import at.petrak.hexcasting.api.utils.TreeList;
import at.petrak.hexcasting.common.lib.HexItems;
import io.netty.buffer.Unpooled;
import miyucomics.hexcellular.*;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import java.nio.file.*;
import java.util.*;

@Mod("hexcellular_acceptance")
public final class HexcellularAcceptance {
 public HexcellularAcceptance() {
  NeoForge.EVENT_BUS.addListener((ServerStartedEvent e)->{e.getServer().overworld().setChunkForced(0,0,true);e.getServer().overworld().getChunk(0,0);});
  NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e)->{if(e.getServer().getTickCount()==10)started(new ServerStartedEvent(e.getServer()));});
 }
 private static void check(boolean ok,String m) { if(!ok) throw new IllegalStateException(m); }
 private CastingVM cast(ServerPlayer p,List<Iota> input,String signature,boolean success) {
  var image=new CastingImage(TreeList.from(input),0,TreeList.empty(),false,false,0,Map.of());
  var vm=new CastingVM(image,new StaffCastEnv(p,InteractionHand.MAIN_HAND));
  var result=vm.queueExecuteAndWrapIota(new PatternIota(HexPattern.fromAngleString(signature,HexDir.SOUTH_WEST)),p.level());
  check(result.getResolutionType().getSuccess()==success,"real VM resolution "+signature+": "+result.getResolutionType());
  return vm;
 }
 private static CompoundTag legacyIota(String type, Tag data) {
  var wrapper = new CompoundTag();
  wrapper.putString("hexcasting:type", type);
  wrapper.put("hexcasting:data", data);
  return wrapper;
 }

 private static void writeData(Path file, CompoundTag data, int version) throws java.io.IOException {
  Files.createDirectories(file.getParent());
  var envelope = new CompoundTag();
  envelope.putInt("DataVersion", version);
  envelope.put("data", data);
  NbtIo.writeCompressed(envelope, file);
 }

 private void verifyLegacy(ServerLevel world, Path profile) throws Exception {
  var server = world.getServer();
  var root = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
  var originalFile = root.resolve("data/hexcellular.dat");
  var marker = profile.resolve("legacy-source.sha256");
  boolean restoring = Files.exists(marker);
  var reference = new PropertyIota("historical-number", true);
  var unknown = legacyIota("other_addon:missing_type", new CompoundTag());
  if (!restoring) {
   var old = new CompoundTag();
   old.put("historical-number", legacyIota("hexcasting:double", DoubleTag.valueOf(42.5)));
   old.put("collision", legacyIota("hexcasting:double", DoubleTag.valueOf(10)));
   old.put("remove-once", legacyIota("hexcasting:double", DoubleTag.valueOf(1)));
   var property = new CompoundTag();
   property.putString("name", reference.getName());
   property.putBoolean("readonly", true);
   var list = new ListTag();
   list.add(legacyIota("hexcellular:property", property));
   list.add(legacyIota("hexcasting:double", DoubleTag.valueOf(73)));
   old.put("historical-list", legacyIota("hexcasting:list", list));
   old.put("unconverted", unknown);
   writeData(originalFile, old, 3465);

   var nativeFlat = new CompoundTag();
   var ops = RegistryOps.create(NbtOps.INSTANCE, world.registryAccess());
   nativeFlat.put("collision", IotaType.TYPED_CODEC.encodeStart(ops, new DoubleIota(99)).getOrThrow());
   writeData(root.resolve("dimensions/minecraft/overworld/data/hexcellular/properties.dat"), nativeFlat,
           net.minecraft.SharedConstants.getCurrentVersion().dataVersion().version());
   Files.writeString(marker, digest(originalFile));
  }
  var state = StateStorage.Companion;
  var player = FakePlayerFactory.getMinecraft(world);
  var read = cast(player, List.of(reference), "aawd", true).getImage().getStack().getLast();
  check(read.equals(new DoubleIota(42.5)) && reference.display().getStyle().isBold(),
          "original saved number is readable by the native glyph and readonly display is bold");
  var result = cast(player, List.of(new PropertyIota("historical-list", false)), "aawd", true)
          .getImage().getStack().getLast();
  check(result instanceof ListIota list && list.getList().sameElements(List.of(reference, new DoubleIota(73))),
          "original list preserves native readonly reference, scalar and order");
  check(state.getProperty(world, "collision").equals(new DoubleIota(99)), "the prior native flat save wins the name collision");
  check(state.getServerState(server).getProperties().get("unconverted").equals(unknown),
          "unsupported provider data is retained byte-for-byte within the owning property");
  check(digest(originalFile).equals(Files.readString(marker)), "disposable original file remains untouched");
  if (restoring) {
   check(!state.listProperties(world).contains("remove-once"), "original data does not repeat-import a removed property");
  } else {
   check(state.getProperty(world, "remove-once").equals(new DoubleIota(1)), "original property imported once");
   state.removeProperty(world, "remove-once");
   check(!state.listProperties(world).contains("remove-once"), "native removal persists past the original source file");
  }
  Files.writeString(profile.resolve("acceptance-result.txt"), "PASS " + Files.readString(profile.resolve("expected-token.txt")));
  org.slf4j.LoggerFactory.getLogger("HexcellularAcceptance").info(restoring ? "HEXCELLULAR LEGACY RESTART PASS" : "HEXCELLULAR LEGACY CAPTURE PASS");
 }

 private static String digest(Path file) throws Exception {
  return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
 }

 private void started(ServerStartedEvent event) {
  var server=event.getServer();var dir=FMLPaths.GAMEDIR.get();
  try {
   check(dir.getFileName().toString().startsWith("acceptance-server"),"isolated fixture profile");
   var level=server.overworld();var state=StateStorage.Companion;
   if (dir.getFileName().toString().contains("property-legacy")) {
    verifyLegacy(level, dir);
    return;
   }
   var marker=dir.resolve("phase1.txt");
   if(Files.exists(marker)) {
    var name=Files.readString(marker).strip();
    check(state.getProperty(level,name).equals(new DoubleIota(42)),"actual saved property survives full JVM restart");
    check(state.getProperty(level,"readonly-reference").equals(new PropertyIota(name,true)),"custom readonly iota persists");
    state.removeProperty(level,name);check(state.getProperty(level,name) instanceof NullIota,"removal reads null");
    Files.writeString(dir.resolve("phase2-pass.txt"),"PASS full process restart, custom iota persistence, removal\n");
   } else {
    var p=FakePlayerFactory.getMinecraft(level);
    p.getInventory().add(new ItemStack(HexItems.CHARGED_AMETHYST.get(),64));
    var created=cast(p,List.of(),"aawe",true);
    check(created.getImage().getStack().size()==1,"creation returns one property");
    var property=(PropertyIota)created.getImage().getStack().getFirst();
    check(p.getInventory().countItem(HexItems.CHARGED_AMETHYST.get())==59,"real creation pays exactly five crystals");
    check(!property.getReadonly()&&state.getProperty(level,property.getName()) instanceof NullIota,"creation initializes null");
    cast(p,List.of(property,new DoubleIota(42)),"aawq",true);
    var read=cast(p,List.of(property),"aawd",true);
    check(read.getImage().getStack().getLast().equals(new DoubleIota(42)),"set/observe production VM");
    var ro=(PropertyIota)cast(p,List.of(property),"aawa",true).getImage().getStack().getLast();
    check(ro.getReadonly()&&ro.getName().equals(property.getName()),"readonly conversion");
    cast(p,List.of(ro,new DoubleIota(99)),"aawq",false);
    check(state.getProperty(level,property.getName()).equals(new DoubleIota(42)),"readonly write cannot mutate state");
    cast(p,List.of(new DoubleIota(1)),"aawd",false);
    var ops=RegistryOps.create(NbtOps.INSTANCE,level.registryAccess());
    check(IotaType.TYPED_CODEC.parse(ops,IotaType.TYPED_CODEC.encodeStart(ops,ro).getOrThrow()).getOrThrow().equals(ro),"typed NBT roundtrip");
    var buf=new RegistryFriendlyByteBuf(Unpooled.buffer(),level.registryAccess());
    try { IotaType.TYPED_STREAM_CODEC.encode(buf,ro);check(IotaType.TYPED_STREAM_CODEC.decode(buf).equals(ro)&&buf.readableBytes()==0,"registry wire roundtrip"); } finally {buf.release();}
    state.setProperty(level,"readonly-reference",ro);
    // FakePlayer suppresses vanilla item drops; use a real unconnected player data fixture
    // for this command case, without logging in or touching authentication.
    var overflowPlayer=new ServerPlayer(server,level,new com.mojang.authlib.GameProfile(UUID.fromString("025842da-c973-41f1-8467-a8fc23374554"),"OverflowFixture"),net.minecraft.server.level.ClientInformation.createDefault());
    overflowPlayer.setPos(0,80,0);level.getChunk(0,0);
    overflowPlayer.getInventory().clearContent();
    for(int slot=0;slot<36;slot++)overflowPlayer.getInventory().setItem(slot,new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,64));
    check(overflowPlayer.getInventory().getFreeSlot()==-1&&!overflowPlayer.hasInfiniteMaterials(),"survival inventory full precondition");
    var tossed=new java.util.concurrent.atomic.AtomicReference<net.minecraft.world.entity.item.ItemEntity>();
    NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.item.ItemTossEvent toss)->{if(toss.getPlayer()==overflowPlayer)tossed.set(toss.getEntity());});
    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withEntity(overflowPlayer), "hexcellular giveProperty overflow-test");
    check(tossed.get()!=null && tossed.get().getItem().is(HexItems.THOUGHT_KNOT.get()),"full inventory emits actual vanilla property-knot toss event; inventory knots="+overflowPlayer.getInventory().countItem(HexItems.THOUGHT_KNOT.get()));
    var emittedHolder=at.petrak.hexcasting.api.HexAPI.instance().findIotaHolder(tossed.get().getItem());
    check(emittedHolder!=null&&emittedHolder.readIota().equals(new PropertyIota("overflow-test",false)),"dropped knot retains exact custom property iota");
    Files.writeString(marker,property.getName());
    Files.writeString(dir.resolve("phase1-pass.txt"),"PASS four real VM patterns, readonly rejection, wrong-type mishap, NBT/wire codecs\n");
   }
   Files.writeString(dir.resolve("acceptance-result.txt"),"PASS " + Files.readString(dir.resolve("expected-token.txt")));
   org.slf4j.LoggerFactory.getLogger("HexcellularAcceptance").info("HEXCELLULAR ACCEPTANCE PASS");
  } catch(Throwable t) {
   org.slf4j.LoggerFactory.getLogger("HexcellularAcceptance").error("HEXCELLULAR ACCEPTANCE FAIL",t);
   try { Files.writeString(dir.resolve("failure.txt"),t.toString()); Files.writeString(dir.resolve("acceptance-result.txt"),"FAIL "+t); }catch(Exception ignored){}
  } finally { server.halt(false); }
 }
}
