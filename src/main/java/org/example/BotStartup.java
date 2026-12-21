package org.example;

import club.minnced.discord.jdave.interop.JDaveSessionFactory;
import config.DiscordEnv;
import jakarta.annotation.PreDestroy;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.audio.AudioModuleConfig;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.SelfUser;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.utils.cache.CacheFlag;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class BotStartup implements CommandLineRunner {
    private final CommandListener listener;
    private final DiscordEnv env;
    JDA jda;

    public BotStartup(CommandListener listener, DiscordEnv env) {
        this.listener = listener;
        this.env = env;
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
        var dToken = env.requireDiscordToken();
        System.out.println("DISCORD_TOKEN is set");



        jda = JDABuilder.createDefault(dToken)
                .enableCache(CacheFlag.VOICE_STATE)
                .setAudioModuleConfig(new AudioModuleConfig()
                        .withDaveSessionFactory(new JDaveSessionFactory()))
                .addEventListeners(listener)
                .build()
                .awaitReady();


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
