package org.example;

import club.minnced.discord.jdave.interop.JDaveSessionFactory;
import config.DiscordEnv;
import database.PlayRepository;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.audio.AudioModuleConfig;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.SelfUser;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.utils.cache.CacheFlag;
import org.flywaydb.core.Flyway;

import java.sql.SQLException;
import java.util.List;

public class Main {
    static void main() throws InterruptedException, SQLException {

        String url = System.getenv("DB_URL");
        String user = System.getenv("DB_USER");
        String password = System.getenv("DB_PASSWORD");
        if (url == null || user == null || password == null) {
            throw new IllegalStateException("DB env variables not set");
        }

        Flyway.configure()
                .dataSource(url, user, password)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load()
                .migrate();

        System.out.println("Flyway migrate done");


        var dToken = new DiscordEnv().requireDiscordToken();
        System.out.println("DISCORD_TOKEN is set");
        JDA jda = JDABuilder.createDefault(dToken)
                .enableCache(CacheFlag.VOICE_STATE)
                .setAudioModuleConfig(new AudioModuleConfig()
                        .withDaveSessionFactory(new JDaveSessionFactory()))
                .addEventListeners(new CommandListener())
                .build()
                .awaitReady();

        SelfUser bot = jda.getSelfUser();

        System.out.println("BOT IS STARTED: ");
        System.out.println("BOT name: " + bot.getName());
        System.out.println("BOT id: " + bot.getId());
        System.out.println("BOT servers amount: " + jda.getGuilds().size());
        System.out.println("BOT ping discord API: " + jda.getGatewayPing() + " ms");

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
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
        }));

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

        var repo = new PlayRepository();
        long eventId = repo.insertPlayEvent(1579551327829102594L, 3L, 88L);
        repo.topSoundsLast30Days(1579551327829102594L)
                .forEach(row -> System.out.println(row.name() + " -> " + row.playCount()));
        System.out.println("inserted play_event id=" + eventId);

        long soundId = 3L;
        repo.incrementPlayCountAtomic(soundId);
        repo.incrementPlayCountAtomic(soundId);
        System.out.println("incremented play_count twice for soundId=" + soundId);
        long guildId = 1579551327829102594L;
        long userId = 88L;

        repo.recordPlay(guildId, soundId, userId);
        System.out.println("recordPlay ok");
    }


}
