package org.example;

import com.sedmelluq.discord.lavaplayer.player.AudioLoadResultHandler;
import com.sedmelluq.discord.lavaplayer.player.AudioPlayer;
import com.sedmelluq.discord.lavaplayer.player.AudioPlayerManager;
import com.sedmelluq.discord.lavaplayer.player.DefaultAudioPlayerManager;
import com.sedmelluq.discord.lavaplayer.player.event.AudioEventAdapter;
import com.sedmelluq.discord.lavaplayer.source.AudioSourceManagers;
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException;
import com.sedmelluq.discord.lavaplayer.track.AudioPlaylist;
import com.sedmelluq.discord.lavaplayer.track.AudioTrack;
import com.sedmelluq.discord.lavaplayer.track.AudioTrackEndReason;
import net.dv8tion.jda.api.entities.Guild;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

public class MusicManager extends AudioEventAdapter {
    private final AudioPlayerManager playerManager;
    private final AudioPlayer player;
    private final BlockingQueue<AudioTrack> queue = new LinkedBlockingQueue<>(5);
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicLong generation = new AtomicLong();

    public MusicManager() {
        this.playerManager = new DefaultAudioPlayerManager();

        AudioSourceManagers.registerRemoteSources(playerManager);
        AudioSourceManagers.registerLocalSource(playerManager);

        this.player = playerManager.createPlayer();
        this.player.addListener(this);
    }

    public void loadAndPlay(Guild guild, String path) {
        guild.getAudioManager().setSendingHandler(new AudioPlayerSendHandler(player));
        long mine = generation.get();

        playerManager.loadItemOrdered(this, path, new AudioLoadResultHandler() {
            @Override
            public void trackLoaded(AudioTrack track) {
                enqueue(mine, track);
            }

            @Override
            public void playlistLoaded(AudioPlaylist playlist) {
                if (playlist.getTracks().isEmpty()) {
                    return;
                }
                AudioTrack selected = playlist.getSelectedTrack() != null
                        ? playlist.getSelectedTrack()
                        : playlist.getTracks().getFirst();
                enqueue(mine, selected);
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

    private void enqueue(long mine, AudioTrack track) {
        worker.execute(() -> {
            if (generation.get() != mine) return;
            if (!queue.offer(track)) {
                System.out.println("queue is full: " + track.getInfo().title);
                return;
            }
            startIfIdle();
        });
    }

    public void skip() {
        worker.execute(() -> player.startTrack(queue.poll(), false));
    }

    public void stop() {
        generation.incrementAndGet();
        worker.execute(() -> {
            queue.clear();
            player.stopTrack();
        });
    }

    @Override
    public void onTrackEnd(AudioPlayer player, AudioTrack track, AudioTrackEndReason endReason) {
        if (endReason.mayStartNext) {
            worker.execute(this::startIfIdle);
        }
    }

    private void startIfIdle() {
        if (player.getPlayingTrack() != null) return;
        AudioTrack next = queue.poll();
        if (next != null) {
            player.startTrack(next, false);
            System.out.println("playing: " + next.getInfo().title);
        }
    }

    public void shutdownWorker() {
        worker.shutdownNow();
    }
}