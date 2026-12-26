package config;

import club.minnced.discord.jdave.interop.JDaveSessionFactory;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.audio.AudioModuleConfig;
import net.dv8tion.jda.api.utils.cache.CacheFlag;
import org.example.CommandListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("!no-discord")
public class DeclareBeans {
    private final DiscordEnv env;
    private final CommandListener listener;

    public DeclareBeans(DiscordEnv env, CommandListener listener) {
        this.env = env;
        this.listener = listener;
    }

    @Bean(destroyMethod = "shutdown")
    public JDA jda() throws InterruptedException {
        var dToken = env.requireDiscordToken();
        return JDABuilder.createDefault(dToken)
                .enableCache(CacheFlag.VOICE_STATE)
                .setAudioModuleConfig(new AudioModuleConfig()
                        .withDaveSessionFactory(new JDaveSessionFactory()))
                .addEventListeners(listener)
                .build()
                .awaitReady();
    }
}
