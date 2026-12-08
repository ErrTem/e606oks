package org.example;

import config.DiscordEnv;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.SelfUser;

public class Main {
    static void main() throws InterruptedException {
        var dToken = new DiscordEnv().requireDiscordToken();
        System.out.println("DISCORD_TOKEN is set");
        JDA api = JDABuilder.createDefault(dToken).build().awaitReady();

        SelfUser bot = api.getSelfUser();

        System.out.println("BOT IS STARTED: ");
        System.out.println("BOT name: "  + bot.getName());
        System.out.println("BOT id: " + bot.getId());
        System.out.println("BOT servers amount: " + api.getGuilds().size());
        System.out.println("BOT ping discord API: " + api.getGatewayPing() + " ms");

        Runtime.getRuntime().addShutdownHook(new Thread(()-> {
            System.out.println("Stopping bot...");
            api.shutdown();

            try {
                if(!api.awaitShutdown(java.time.Duration.ofSeconds(10))) {
                    System.out.println("Waiting time expired, forced stop...");
                    api.shutdownNow();
                }
            } catch (InterruptedException e) {
                api.shutdownNow();
                Thread.currentThread().interrupt();
            }

            System.out.println("BOT SUCCESSFULLY STOPPED");
        }));

    }
}
