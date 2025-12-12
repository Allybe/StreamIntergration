package streamintergration;

import com.github.philippheuer.credentialmanager.CredentialManager;
import com.github.philippheuer.credentialmanager.CredentialManagerBuilder;
import com.github.philippheuer.credentialmanager.domain.Credential;
import com.github.twitch4j.TwitchClient;
import com.github.twitch4j.TwitchClientBuilder;
import com.github.twitch4j.chat.events.channel.ChannelMessageEvent;
import com.github.twitch4j.chat.events.channel.FollowEvent;
import com.github.twitch4j.chat.events.channel.SubscriptionEvent;
import com.github.twitch4j.common.events.domain.EventUser;
import com.github.twitch4j.pubsub.domain.ChannelPointsRedemption;
import com.github.twitch4j.pubsub.domain.ChannelPointsReward;
import com.github.twitch4j.pubsub.events.RewardRedeemedEvent;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import net.fabricmc.api.ModInitializer;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class StreamIntergration implements ModInitializer {
	public static final String MOD_ID = "streamintergration";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        String channelName = "SysTheCat";

        TwitchClient twitchClient = TwitchClientBuilder.builder()
                .withEnableHelix(true)
                .withEnableChat(true)
                .build();

        twitchClient.getChat().joinChannel(channelName);
        twitchClient.getEventManager().onEvent(ChannelMessageEvent.class, event -> {
            sendChatMessage(Source.TWITCH, event.getMessage(), event.getUser().getName());
        });
        //TODO: add toasts for each event
        twitchClient.getEventManager().onEvent(FollowEvent.class, event -> {
            Minecraft.getInstance().execute(() -> {
                Minecraft client = Minecraft.getInstance();
                client.gui.getChat().addMessage(Component.literal(event.getUser().getName() + " has started following! Thank you!"));
            });
        });

        twitchClient.getEventManager().onEvent(SubscriptionEvent.class, event -> {
            Minecraft.getInstance().execute(() -> {
                Minecraft client = Minecraft.getInstance();
                if (event.getGifted()) {
                    client.gui.getChat().addMessage(Component.literal(event.getGiftedBy().getName() + " gifted " + event.getGiftMonths() + " months! Thank you!"));
                } else {
                    client.gui.getChat().addMessage(Component.literal(event.getUser().getName() + " has subscribed! Thank you! "));
                }
            });
        });

        twitchClient.getEventManager().onEvent(RewardRedeemedEvent.class, (event) -> {
            ChannelPointsRedemption redemption = event.getRedemption();
            LOGGER.debug(redemption.getReward().getId());
        });

        HttpServer server = null;
        try {
            server = HttpServer.create(new InetSocketAddress(8000), 0);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        server.createContext("/message", new MessageHandler());
        server.setExecutor(null);
        server.start();
    }

    public static void sendChatMessage(Source source, String message, String authorName) {
        Minecraft.getInstance().execute(() -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
                if (source == Source.TWITCH) {
                    String builder =  " Twitch | " + authorName + ": " + message;
                    client.gui.getChat().addMessage(Component.literal(builder));
                } else  {
                    String builder =  " YouTube | " + authorName + ": " + message;
                    client.gui.getChat().addMessage(Component.literal(builder));
                }
            }
        });
    }

    static class MessageHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                InputStream requestBody = exchange.getRequestBody();
                String message = new String(requestBody.readAllBytes(), StandardCharsets.UTF_8);
                sendChatMessage(Source.YT, message, "null");

                exchange.sendResponseHeaders(200, 0);
                OutputStream os = exchange.getResponseBody();
                os.close();
            } else {
                exchange.sendResponseHeaders(405, 0);
                OutputStream os = exchange.getResponseBody();
                os.close();
            }
        }
    }

    public enum Source {
        TWITCH,
        YT
    }

    public enum AlertType {
        FOLLOW,
        CHANNEL_REWARD,
        SUBSCRIPTION,
        OTHER
    }
}