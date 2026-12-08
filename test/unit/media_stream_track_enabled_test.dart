import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';

import 'package:flutter_webrtc/src/native/media_stream_track_impl.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  const peerConnectionId = 'pc-track-enabled-test';
  const trackId = 'track-enabled-test';
  final methodChannel = MethodChannel('FlutterWebRTC.Method');
  final enabledValues = <bool>[];
  Object? methodError;

  setUp(() {
    enabledValues.clear();
    methodError = null;
    methodChannel.setMockMethodCallHandler((MethodCall methodCall) async {
      if (methodCall.method == 'mediaStreamTrackSetEnable') {
        enabledValues.add(methodCall.arguments['enabled'] as bool);
        if (methodError case final error?) throw error;
      }
      return null;
    });
  });

  tearDown(() {
    methodChannel.setMockMethodCallHandler(null);
  });

  test('consumes channel failures and allows later enable/disable calls',
      () async {
    final track = MediaStreamTrackNative(
        trackId, 'label', 'video', true, peerConnectionId);

    methodError = PlatformException(code: 'failure', message: 'failed');
    track.enabled = false;
    await Future<void>.delayed(Duration.zero);

    expect(track.enabled, isFalse);
    expect(enabledValues, [false]);

    methodError = MissingPluginException('method is unavailable');
    track.enabled = true;
    await Future<void>.delayed(Duration.zero);

    expect(track.enabled, isTrue);
    expect(enabledValues, [false, true]);

    methodError = null;
    track.enabled = false;
    await Future<void>.delayed(Duration.zero);

    expect(track.enabled, isFalse);
    expect(enabledValues, [false, true, false]);
  });
}
