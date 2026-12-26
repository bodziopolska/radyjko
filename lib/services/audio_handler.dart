import 'dart:io';
import 'package:audio_service/audio_service.dart';
import 'package:flutter/services.dart';
import 'package:just_audio/just_audio.dart';

/// Audio handler that integrates just_audio with audio_service for
/// background playback and system notification controls.
class RadioAudioHandler extends BaseAudioHandler with SeekHandler {
  final AudioPlayer _player = AudioPlayer();

  /// Decodes HTML entities like &#281; -> ę, &#x142; -> ł, &amp; -> &
  static String decodeHtmlEntities(String text) {
    // Decode numeric entities: &#NNN;
    text = text.replaceAllMapped(
      RegExp(r'&#(\d+);'),
      (m) => String.fromCharCode(int.parse(m.group(1)!)),
    );
    // Decode hex entities: &#xHHH;
    text = text.replaceAllMapped(
      RegExp(r'&#x([0-9a-fA-F]+);'),
      (m) => String.fromCharCode(int.parse(m.group(1)!, radix: 16)),
    );
    // Decode common named entities
    text = text.replaceAll('&amp;', '&');
    text = text.replaceAll('&lt;', '<');
    text = text.replaceAll('&gt;', '>');
    text = text.replaceAll('&quot;', '"');
    text = text.replaceAll('&apos;', "'");
    text = text.replaceAll('&nbsp;', ' ');
    return text;
  }

  AudioPlayer get player => _player;

  /// Whether the stream is logically "paused" (stopped but resumable).
  bool _isPaused = false;
  bool get isPaused => _isPaused;

  RadioAudioHandler() {
    // Broadcast playback state changes to the system.
    _player.playbackEventStream.map(_transformEvent).listen((state) {
      playbackState.add(state);
    });
  }

  /// Plays the current media item (radio station stream).
  @override
  Future<void> play() async {
    _isPaused = false;
    if (mediaItem.value != null) {
      await _player.setUrl(mediaItem.value!.id);
    }
    await _player.play();
  }

  /// Pauses the current stream.
  /// For live radio we must stop the player to avoid wasting data,
  /// but we keep the mediaItem and show a "paused" notification.
  @override
  Future<void> pause() async {
    _isPaused = true;
    await _player.stop();
    // Manually emit a "paused" playback state so the notification stays
    // visible with a Play button instead of disappearing.
    playbackState.add(PlaybackState(
      controls: [
        MediaControl.play,
        MediaControl.stop,
      ],
      systemActions: const {
        MediaAction.play,
        MediaAction.stop,
      },
      androidCompactActionIndices: const [0, 1],
      processingState: AudioProcessingState.ready,
      playing: false,
    ));
  }

  /// Stops playback completely and dismisses the notification.
  @override
  Future<void> stop() async {
    _isPaused = false;
    await _player.stop();
    // Clear media item so the notification disappears.
    mediaItem.add(null);
    await super.stop();
  }

  @override
  Future<void> onTaskRemoved() async {
    await stop();
    try {
      await const MethodChannel('com.radyjkoon/tile')
          .invokeMethod('updateTile', {
            'isPlaying': false,
            'stationName': 'RadyjkoON',
            'songTitle': '',
          })
          .timeout(const Duration(milliseconds: 300));
    } catch (_) {}
    await super.onTaskRemoved();
    // Forcefully exit the app when removed from recents
    exit(0);
  }

  /// Sets a new radio station URL and starts playing.
  Future<void> playStation({
    required String url,
    required String title,
    String? artUri,
    String? album,
  }) async {
    _isPaused = false;
    final stationName = title;
    final artistSubtitle = album ?? stationName;
    final uri = (artUri != null && artUri.isNotEmpty) ? Uri.tryParse(artUri) : null;

    // Update the media item metadata shown in the notification.
    final item = MediaItem(
      id: url,
      title: stationName,
      album: artistSubtitle,
      artist: artistSubtitle,
      displayTitle: stationName,
      displaySubtitle: artistSubtitle,
      artUri: uri,
      playable: true,
    );
    mediaItem.add(item);

    await _player.setUrl(url);
    await _player.play();
  }

  /// Updates notification with song title, artist/station, and optional artwork.
  void updateMediaDetails({
    required String title,
    String? artist,
    String? artUri,
  }) {
    final currentItem = mediaItem.value;
    if (currentItem != null) {
      final uri = (artUri != null && artUri.isNotEmpty) ? Uri.tryParse(artUri) : null;
      mediaItem.add(MediaItem(
        id: currentItem.id,
        title: title,
        album: currentItem.album,
        artist: artist ?? currentItem.album,
        genre: currentItem.genre,
        duration: currentItem.duration,
        artUri: uri ?? currentItem.artUri,
        playable: currentItem.playable,
        displayTitle: title,
        displaySubtitle: artist ?? currentItem.album,
        displayDescription: currentItem.displayDescription,
        extras: currentItem.extras,
      ));
    }
  }

  /// Reverts notification back to station name and station logo.
  void resetToStation({
    required String stationName,
    String? artUri,
  }) {
    final currentItem = mediaItem.value;
    if (currentItem != null) {
      final uri = (artUri != null && artUri.isNotEmpty) ? Uri.tryParse(artUri) : null;
      mediaItem.add(MediaItem(
        id: currentItem.id,
        title: stationName,
        album: currentItem.album,
        artist: currentItem.album,
        genre: currentItem.genre,
        duration: currentItem.duration,
        artUri: uri,
        playable: currentItem.playable,
        displayTitle: stationName,
        displaySubtitle: currentItem.album,
        displayDescription: currentItem.displayDescription,
        extras: currentItem.extras,
      ));
    }
  }

  void updateArtwork(String? artUri) {
    final currentItem = mediaItem.value;
    if (currentItem != null) {
      final uri = (artUri != null && artUri.isNotEmpty) ? Uri.tryParse(artUri) : null;
      mediaItem.add(MediaItem(
        id: currentItem.id,
        title: currentItem.title,
        album: currentItem.album,
        artist: currentItem.artist,
        genre: currentItem.genre,
        duration: currentItem.duration,
        artUri: uri,
        playable: currentItem.playable,
        displayTitle: currentItem.displayTitle,
        displaySubtitle: currentItem.displaySubtitle,
        displayDescription: currentItem.displayDescription,
        extras: currentItem.extras,
      ));
    }
  }

  /// Transforms just_audio events into audio_service PlaybackState
  /// so the system notification shows the correct controls.
  PlaybackState _transformEvent(PlaybackEvent event) {
    return PlaybackState(
      controls: [
        if (_player.playing) MediaControl.pause else MediaControl.play,
        MediaControl.stop,
      ],
      systemActions: const {
        MediaAction.play,
        MediaAction.pause,
        MediaAction.stop,
      },
      androidCompactActionIndices: const [0, 1],
      processingState: _mapProcessingState(_player.processingState),
      playing: _player.playing,
      updatePosition: _player.position,
      bufferedPosition: _player.bufferedPosition,
      speed: _player.speed,
    );
  }

  AudioProcessingState _mapProcessingState(ProcessingState state) {
    switch (state) {
      case ProcessingState.idle:
        return AudioProcessingState.idle;
      case ProcessingState.loading:
        return AudioProcessingState.loading;
      case ProcessingState.buffering:
        return AudioProcessingState.buffering;
      case ProcessingState.ready:
        return AudioProcessingState.ready;
      case ProcessingState.completed:
        return AudioProcessingState.completed;
    }
  }
}
