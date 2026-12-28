package config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "discord")
@Validated
public record DiscordProperties(@NotBlank String token) {
    @Override
    public String toString() {
        return "DiscordProperties[token=***]";
    }
}
