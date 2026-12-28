package config;

import club.minnced.discord.jdave.interop.JDaveSessionFactory;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.audio.AudioModuleConfig;
import net.dv8tion.jda.api.utils.cache.CacheFlag;
import org.example.CommandListener;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("!no-discord")
@EnableConfigurationProperties(DiscordProperties.class)
public class DeclareBeans {
    private final DiscordProperties properties;
    private final CommandListener listener;

    public DeclareBeans(DiscordProperties properties, CommandListener listener) {
        this.properties = properties;
        this.listener = listener;
    }

    @Bean(destroyMethod = "shutdown")
    public JDA jda() throws InterruptedException {
        return JDABuilder.createDefault(properties.token())
                .enableCache(CacheFlag.VOICE_STATE)
                .setAudioModuleConfig(new AudioModuleConfig()
                        .withDaveSessionFactory(new JDaveSessionFactory()))
                .addEventListeners(listener)
                .build()
                .awaitReady();
    }
}
