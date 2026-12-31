package org.example;

import database.PlayRepository;
import jakarta.annotation.PreDestroy;
import jakarta.validation.constraints.NotNull;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.GuildVoiceState;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.middleman.MessageChannel;
import net.dv8tion.jda.api.entities.channel.unions.AudioChannelUnion;
import net.dv8tion.jda.api.events.guild.voice.GuildVoiceUpdateEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import org.springframework.stereotype.Component;

import java.awt.*;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.*;

@Component
public class CommandListener extends ListenerAdapter {
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private final ThreadFactory factory = Thread.ofVirtual().name("bot-cmd-", 0)
            .uncaughtExceptionHandler((thread,throwable)-> {
                System.err.println("Unhandled error in " + thread.getName());
                throwable.printStackTrace(System.err);
            })
            .factory();
    private final ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
    private final GuildMusicRegistry musicRegistry = new GuildMusicRegistry();
    private final PlayRepository playRepository;
    private final Map<Long, ScheduledFuture<?>> leaveTasks = new ConcurrentHashMap<>();

    public CommandListener(PlayRepository playRepository) {
        this.playRepository = playRepository;
    }

    public PlayRepository getPlayRepository() {
        return playRepository;
    }

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (event.getAuthor().isBot()) return;
        // We don't want to respond to other bot accounts, including ourself
        Message message = event.getMessage();
        String content = message.getContentRaw();
        // getContentRaw() is an atomic getter
        // getContentDisplay() is a lazy getter which modifies the content for e.g. console view (strip discord formatting)
        if (content.equals("!ping")) {
            MessageChannel channel = event.getChannel();
            channel.sendMessage("Pong!").queue(); // Important to call .queue() on the RestAction returned by sendMessage(...)
        }
    }

    @Override
    public void onGuildVoiceUpdate(@NotNull GuildVoiceUpdateEvent event) {
        Guild guild = event.getGuild();
        long guildId = guild.getIdLong();

        GuildVoiceState botVoiceState = guild.getSelfMember().getVoiceState();
        AudioChannelUnion botChannel = botVoiceState != null ? botVoiceState.getChannel() : null;

        if (botChannel == null) {
            cancelLeave(guildId);
            return;
        }

        if (hasHumanListeners(botChannel)) {
            cancelLeave(guildId);
        } else {
            scheduleLeave(guild, guildId);
        }
    }

    private boolean hasHumanListeners(AudioChannelUnion channel) {
        return channel.getMembers().stream()
                .anyMatch(member -> !member.getUser().isBot());
    }

    private void scheduleLeave(Guild guild, long guildId) {
        leaveTasks.computeIfAbsent(guildId, id -> scheduler.schedule(() -> {
            leaveTasks.remove(id);

            GuildVoiceState currentState = guild.getSelfMember().getVoiceState();
            AudioChannelUnion currentChannel = currentState != null ? currentState.getChannel() : null;

            if (currentChannel != null && !hasHumanListeners(currentChannel)) {
                this.musicRegistry.getOrCreate(guild.getIdLong())
                        .stop();
                guild.getAudioManager().closeAudioConnection();

            }
        }, 1, TimeUnit.MINUTES));
    }

    private void cancelLeave(long guildId) {
        ScheduledFuture<?> task = leaveTasks.remove(guildId);
        if (task != null) {
            task.cancel(false);
        }
    }

    @PreDestroy
    public void shutdownScheduler() {
        leaveTasks.values().forEach(task -> task.cancel(false));
        leaveTasks.clear();
        scheduler.shutdownNow();
        executor.shutdownNow();
        musicRegistry.stopAllWorkers();
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        switch (event.getName()) {
            case "hello" -> {
                OptionMapping nameOption = event.getOption("name");
                String name = (nameOption != null) ? nameOption.getAsString() : event.getUser().getName();

                event.reply("Hello, small dick " + name + "!")
                        .setEphemeral(true)
                        .queue();
            }

            case "serverinfo" -> {
                Guild guild = event.getGuild();
                if (guild == null) {
                    event.reply("can use only on the server")
                            .setEphemeral(true)
                            .queue();
                    return;
                }

                event.deferReply(true).queue();
                long id = guild.getIdLong();
                System.out.println(Thread.currentThread().getName() + "SERVERINFO");
                executor.execute(()-> {
                    try {
                        var sounds = playRepository.topSoundsLast30Days(id);
                        for (var sound : sounds) {
                            System.out.println(sound.name());
                            System.out.println(sound.playCount());
                        }
                    } catch (RuntimeException e) {
                        System.out.println("top sounds failed: " + e.getMessage());
                    }
                });

                EmbedBuilder embed = new EmbedBuilder()
                        .setTitle("Server info")
                        .setColor(new Color(88, 101, 242))
                        .setThumbnail(guild.getIconUrl())
                        .addField("Name", guild.getName(), true)
                        .addField("Server Id", "`" + guild.getId() + "`", true)
                        .addField("Members", String.valueOf(guild.getMemberCount()), true)
                        .setFooter("Asked: " + event.getUser().getName(), event.getUser().getEffectiveAvatarUrl())
                        .setTimestamp(Instant.now());
                event.getHook().sendMessageEmbeds(embed.build()).queue();
            }

            case "play" -> {
                var member = event.getMember();
                if (member == null) {
                    event.reply("join voice channel first").setEphemeral(true).queue();
                    return;
                }

                var voice = member.getVoiceState();
                if (voice == null || voice.getChannel() == null) {
                    event.reply("join voice channel first").setEphemeral(true).queue();
                    return;
                }

                var guild = event.getGuild();
                if (guild == null) {
                    event.reply("can use only on the server").setEphemeral(true).queue();
                    return;
                }

                var pathOption = event.getOption("sound");
                if (pathOption == null) {
                    event.reply("path is required").setEphemeral(true).queue();
                    return;
                }
                String path = pathOption.getAsString();

                var voiceChannel = voice.getChannel();
                event.deferReply(true).queue();
                executor.execute(()-> {
                    try {
                        guild.getAudioManager().openAudioConnection(voiceChannel);
                        this.musicRegistry.getOrCreate(guild.getIdLong())
                                .loadAndPlay(guild, path);
                        event.getHook().sendMessage("Starting "+path).queue();
                    } catch(Exception e) {
                        e.printStackTrace();
                        event.getHook().sendMessage("play failed "+path).queue();
                    }
                });

            }

            case "stop" -> {
                var guild = event.getGuild();
                if (guild == null) {
                    event.reply("can use only on the server").setEphemeral(true).queue();
                    return;
                }

                var audio = guild.getAudioManager();
                var botChannel = audio.getConnectedChannel();
                if (!audio.isConnected() || botChannel == null) {
                    event.reply("bot is not connected to the voice channel").setEphemeral(true).queue();
                    return;
                }

                var member = event.getMember();
                var voiceState = (member != null) ? member.getVoiceState() : null;
                var userChannel = (voiceState != null) ? voiceState.getChannel() : null;

                if (userChannel == null || !userChannel.equals(botChannel)) {
                    event.reply("use the same channel as a bot").setEphemeral(true).queue();
                    return;
                }

                this.musicRegistry.getOrCreate(guild.getIdLong())
                        .stop();
                audio.closeAudioConnection();

                event.reply("playing stopped")
                        .setEphemeral(true)
                        .queue();
            }


        }
    }

}
