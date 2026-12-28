package org.example;

import com.sedmelluq.discord.lavaplayer.player.AudioLoadResultHandler;
import com.sedmelluq.discord.lavaplayer.player.AudioPlayer;
import com.sedmelluq.discord.lavaplayer.player.AudioPlayerManager;
import com.sedmelluq.discord.lavaplayer.player.DefaultAudioPlayerManager;
import com.sedmelluq.discord.lavaplayer.source.AudioSourceManagers;
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException;
import com.sedmelluq.discord.lavaplayer.track.AudioPlaylist;
import com.sedmelluq.discord.lavaplayer.track.AudioTrack;
import net.dv8tion.jda.api.entities.Guild;

import java.util.concurrent.ScheduledExecutorService;

public class MusicManager {
    private final AudioPlayerManager playerManager;
    private final AudioPlayer player;

    public MusicManager() {
        this.playerManager = new DefaultAudioPlayerManager();

        AudioSourceManagers.registerRemoteSources(playerManager);
        AudioSourceManagers.registerLocalSource(playerManager);

        this.player = playerManager.createPlayer();
    }

    public void loadAndPlay(Guild guild, String path) {
        //link to server audiomanager
        guild.getAudioManager().setSendingHandler(new AudioPlayerSendHandler(player));

        playerManager.loadItem(path, new AudioLoadResultHandler() {
            @Override
            public void trackLoaded(AudioTrack track) {
                player.playTrack(track);
                System.out.println("playing: " + track.getInfo().title);
            }

            @Override
            public void playlistLoaded(AudioPlaylist playlist) {
                player.playTrack(playlist.getTracks().getFirst());

            }

            @Override
            public void noMatches() {
                System.out.println("no track found " + path);

            }

            @Override
            public void loadFailed(FriendlyException exception) {
                System.out.println("Error loading track " + exception.getMessage());

            }
        });
    }

    public void stop() {
        player.stopTrack();
    }
}
