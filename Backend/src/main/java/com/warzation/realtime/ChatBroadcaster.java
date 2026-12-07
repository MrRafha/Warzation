package com.warzation.realtime;

import com.warzation.application.world.ChatService;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.WebSocketSession;

/**
 * Avisa os cidadãos do país, no canal do mundo, que o chat ou o anúncio
 * mudou; o cliente busca o chat de novo por HTTP. Quem é de outro país não
 * recebe nada.
 */
@Component
public class ChatBroadcaster {

    private final SessionRegistry registry;
    private final RealtimeSender sender;
    private final ChatService chatService;

    public ChatBroadcaster(SessionRegistry registry, RealtimeSender sender, ChatService chatService) {
        this.registry = registry;
        this.sender = sender;
        this.chatService = chatService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChatChanged(ChatService.ChatChanged event) {
        ServerMessage message = ServerMessage.of(ServerMessage.Types.COUNTRY_CHAT, null, event.worldId(),
                Map.of("countryId", event.countryId()));
        for (WebSocketSession session : registry.sessionsIn(WorldStateBroadcaster.channel(event.worldId()))) {
            registry.playerOf(session.getId())
                    .filter(player -> chatService.isMember(event.worldId(), event.countryId(), player.id()))
                    .ifPresent(player -> sender.send(session, message));
        }
    }
}
