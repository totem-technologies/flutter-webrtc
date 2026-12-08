package com.cloudwebrtc.webrtc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertThrows;

import org.junit.Test;
import org.webrtc.MediaStreamTrack;

public class MethodCallHandlerImplTrackEnabledTest {
  private static final String DISPOSED_RTP_SENDER = "RtpSender has been disposed.";
  private static final String DISPOSED_MEDIA_TRACK = "MediaStreamTrack has been disposed.";

  @Test
  public void wrapsDisposedSenderFailureFromLookup() {
    MethodCallHandlerImpl.TrackEnableException exception =
        assertThrows(
            MethodCallHandlerImpl.TrackEnableException.class,
            () -> MethodCallHandlerImpl.setTrackEnabled(
                () -> { throw new IllegalStateException(DISPOSED_RTP_SENDER); }, false));

    assertEquals(DISPOSED_RTP_SENDER, exception.getMessage());
    assertEquals(DISPOSED_RTP_SENDER, exception.getCause().getMessage());
  }

  @Test
  public void wrapsDisposedTrackFailureWhileReadingEnabled() {
    IllegalStateException disposed = new IllegalStateException(DISPOSED_MEDIA_TRACK);
    TestTrack track = new TestTrack(false) {
      @Override
      public boolean enabled() {
        throw disposed;
      }
    };

    MethodCallHandlerImpl.TrackEnableException exception =
        assertThrows(
            MethodCallHandlerImpl.TrackEnableException.class,
            () -> MethodCallHandlerImpl.setTrackEnabled(() -> track, true));

    assertSame(disposed, exception.getCause());
  }

  @Test
  public void enablesAndDisablesLiveTrack() {
    TestTrack track = new TestTrack(true);

    MethodCallHandlerImpl.setTrackEnabled(() -> track, false);
    assertFalse(track.enabled());

    MethodCallHandlerImpl.setTrackEnabled(() -> track, true);
    assertTrue(track.enabled());
  }

  @Test
  public void recoversFromDisposedLookupAndTogglesLaterLiveTrack() {
    MediaStreamTrack[] currentTrack = {null};
    MethodCallHandlerImpl.TrackLookup lookup = () -> {
      if (currentTrack[0] == null) {
        throw new IllegalStateException(DISPOSED_RTP_SENDER);
      }
      return currentTrack[0];
    };
    assertThrows(
        MethodCallHandlerImpl.TrackEnableException.class,
        () -> MethodCallHandlerImpl.setTrackEnabled(lookup, true));

    TestTrack liveTrack = new TestTrack(false);
    currentTrack[0] = liveTrack;
    MethodCallHandlerImpl.setTrackEnabled(lookup, true);
    assertTrue(liveTrack.enabled());

    MethodCallHandlerImpl.setTrackEnabled(lookup, false);
    assertFalse(liveTrack.enabled());
  }

  @Test
  public void togglesReplacementAfterLateRemovalOfPreviousTrack() {
    RemoteTrackRegistry<MediaStreamTrack> registry = new RemoteTrackRegistry<>();
    TestTrack previousTrack = new TestTrack(false);
    TestTrack replacementTrack = new TestTrack(false);
    registry.put("video", previousTrack);
    registry.put("video", replacementTrack);

    assertFalse(registry.remove("video", previousTrack));
    MethodCallHandlerImpl.setTrackEnabled(() -> registry.get("video"), true);

    assertSame(replacementTrack, registry.get("video"));
    assertFalse(previousTrack.enabled());
    assertTrue(replacementTrack.enabled());
  }

  @Test
  public void wrapsDisposedTrackFailureWhileSettingEnabled() {
    IllegalStateException disposed = new IllegalStateException(DISPOSED_MEDIA_TRACK);
    TestTrack track = new TestTrack(false) {
      @Override
      public boolean setEnabled(boolean enabled) {
        throw disposed;
      }
    };

    MethodCallHandlerImpl.TrackEnableException exception =
        assertThrows(
            MethodCallHandlerImpl.TrackEnableException.class,
            () -> MethodCallHandlerImpl.setTrackEnabled(() -> track, true));

    assertSame(disposed, exception.getCause());
  }

  @Test
  public void propagatesUnexpectedIllegalStateException() {
    IllegalStateException failure = new IllegalStateException("Unexpected failure");

    IllegalStateException thrown =
        assertThrows(
            IllegalStateException.class,
            () -> MethodCallHandlerImpl.setTrackEnabled(() -> { throw failure; }, true));

    assertSame(failure, thrown);
  }

  @Test
  public void reportsMissingTrack() {
    MethodCallHandlerImpl.TrackEnableException exception =
        assertThrows(
            MethodCallHandlerImpl.TrackEnableException.class,
            () -> MethodCallHandlerImpl.setTrackEnabled(() -> null, true));

    assertEquals("Track not found", exception.getMessage());
  }

  private static class TestTrack extends MediaStreamTrack {
    private boolean enabled;

    TestTrack(boolean enabled) {
      super(1);
      this.enabled = enabled;
    }

    @Override
    public boolean enabled() {
      return enabled;
    }

    @Override
    public boolean setEnabled(boolean enabled) {
      this.enabled = enabled;
      return true;
    }
  }
}
