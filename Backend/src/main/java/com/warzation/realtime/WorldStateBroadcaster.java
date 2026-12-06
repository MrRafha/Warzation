package com.warzation.realtime;

import com.warzation.application.world.WorldChanged;
import com.warzation.application.world.WorldService;
import com.warzation.application.world.WorldSnapshot;
import java.util.Collection;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.WebSocketSession;

/**
 * Envia mundo + mapa a todas as conexões no canal do mundo, só depois que a
 * mudança foi confirmada no banco.
 */
@Component
public class WorldStateBroadcaster {

    /** Canal de um mundo no registro de sessões. */
    public static String channel(String worldId) {
        return "world:" + worldId;
    }

    private final RoomSessionRegistry registry;
    private final RealtimeSender sender;
    private final WorldService worldService;

    public WorldStateBroadcaster(RoomSessionRegistry registry, RealtimeSender sender, WorldService worldService) {
        this.registry = registry;
        this.sender = sender;
        this.worldService = worldService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onWorldChanged(WorldChanged event) {
        Collection<WebSocketSession> sessions = registry.sessionsIn(channel(event.worldId()));
        if (sessions.isEmpty()) {
            return;
        }
        WorldSnapshot snapshot = worldService.snapshot(event.worldId());
        ServerMessage message = ServerMessage.of(ServerMessage.Types.WORLD_STATE, null, event.worldId(), snapshot);
        for (WebSocketSession session : sessions) {
            sender.send(session, message);
        }
    }
}
