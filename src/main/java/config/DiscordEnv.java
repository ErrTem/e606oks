package config;

import org.springframework.stereotype.Component;

@Component
public class DiscordEnv {
    public String requireDiscordToken() {
        String token = System.getenv("DISCORD_TOKEN");
        if (token == null || token.isBlank()) throw new IllegalStateException("DISCORD TOKEN is absent");
        return token;
    }
}
