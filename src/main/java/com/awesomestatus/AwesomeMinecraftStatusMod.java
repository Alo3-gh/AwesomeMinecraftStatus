package com.awesomestatus;
import com.awesomestatus.http.StatusHttpServer;
import com.awesomestatus.service.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger; import org.slf4j.LoggerFactory;
import java.util.concurrent.CompletableFuture; import java.util.concurrent.TimeUnit;
@Mod(AwesomeMinecraftStatusMod.MOD_ID)
public final class AwesomeMinecraftStatusMod {
 public static final String MOD_ID="awesome_minecraft_status"; public static final Logger LOGGER=LoggerFactory.getLogger(MOD_ID); public static final int HTTP_PORT=1313;
 private final PlaytimeService playtimeService=new PlaytimeService(); private final ServerAccessor serverAccessor=new ServerAccessor(); private final SessionTracker sessionTracker=new SessionTracker(); private final ClientLanguageTracker languageTracker=new ClientLanguageTracker(); private final UpdateChecker updateChecker=new UpdateChecker(); private final UpdateNotifier updateNotifier=new UpdateNotifier(updateChecker,new ModLanguages(),languageTracker); private StatusHttpServer httpServer;
 public AwesomeMinecraftStatusMod(){ NeoForge.EVENT_BUS.register(this); updateChecker.setOnUpdateFound(info->serverAccessor.getServer().ifPresent(server->CompletableFuture.delayedExecutor(UpdateNotifier.JOIN_NOTIFY_DELAY_MS,TimeUnit.MILLISECONDS).execute(()->server.execute(()->updateNotifier.notifyOnlineOperators(server))))); }
 @SubscribeEvent public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent e){ if(e.getEntity() instanceof ServerPlayer p){ languageTracker.attach(p.connection); sessionTracker.onJoin(p.getUUID()); updateNotifier.scheduleMaybeNotify(p); } }
 @SubscribeEvent public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent e){ if(e.getEntity() instanceof ServerPlayer p){ sessionTracker.onLeave(p.getUUID()); languageTracker.remove(p.getUUID()); } }
 @SubscribeEvent public void onServerStarted(ServerStartedEvent e){ MinecraftServer s=e.getServer(); serverAccessor.setServer(s); httpServer=new StatusHttpServer(HTTP_PORT,serverAccessor,playtimeService,sessionTracker); try{httpServer.start(); LOGGER.info("Status HTTP API listening on port {}",HTTP_PORT);}catch(Exception x){LOGGER.error("Failed to start status HTTP API on port {}",HTTP_PORT,x);} updateChecker.checkAsync(); }
 @SubscribeEvent public void onServerStopping(ServerStoppingEvent e){ if(httpServer!=null){httpServer.stop();httpServer=null;LOGGER.info("Status HTTP API stopped");} sessionTracker.clear(); updateNotifier.clear(); serverAccessor.setServer(null); }
}
