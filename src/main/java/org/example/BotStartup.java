package org.example;

import jakarta.annotation.PreDestroy;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.SelfUser;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Profile("!no-discord")
public class BotStartup implements CommandLineRunner {
    final JDA jda;

    public BotStartup(JDA jda) {
        this.jda = jda;
    }

    @PreDestroy
    public void stopBot() {
        if (jda == null) {
            return;
        }

        System.out.println("Stopping bot...");
        jda.shutdown();

        try {
            if (!jda.awaitShutdown(java.time.Duration.ofSeconds(10))) {
                System.out.println("Waiting time expired, forced stop...");
                jda.shutdownNow();
            }
        } catch (InterruptedException e) {
            jda.shutdownNow();
            Thread.currentThread().interrupt();
        }

        System.out.println("BOT SUCCESSFULLY STOPPED");
    }


    @Override
    public void run(String... args) throws Exception {
        SelfUser bot = jda.getSelfUser();

        System.out.println("BOT IS STARTED: ");
        System.out.println("BOT name: " + bot.getName());
        System.out.println("BOT id: " + bot.getId());
        System.out.println("BOT servers amount: " + jda.getGuilds().size());
        System.out.println("BOT ping discord API: " + jda.getGatewayPing() + " ms");


        var commands = List.of(
                Commands.slash("hello", "say hi")
                        .addOption(OptionType.STRING, "name", "say ho to who?", false),
                Commands.slash("serverinfo", "Show server info"),
                Commands.slash("play", "music here hehe")
                        .addOption(OptionType.STRING, "sound", "listen me", true),
                Commands.slash("stop", "stop playing and exit")

        );

        for (Guild guild : jda.getGuilds()) {
            guild.updateCommands().addCommands(commands).queue();
        }

    }
}
