package com.entratier.rmul.preview;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Surface;
import android.view.SurfaceHolder;

import com.entratier.rmul.MainActivity;

public final class ScreenPreviewService extends Service {
    public static final String ACTION_START = "com.entratier.rmul.preview.START";
    public static final String ACTION_STOP = "com.entratier.rmul.preview.STOP";
    public static final String EXTRA_RESULT_CODE = "capture_result_code";
    public static final String EXTRA_RESULT_DATA = "capture_result_data";

    private static final String CHANNEL_ID = "rmul_live_preview";
    private static final int NOTIFICATION_ID = 7401;

    private final IBinder binder = new LocalBinder();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private MediaProjection projection;
    private VirtualDisplay virtualDisplay;
    private Surface previewSurface;
    private SurfaceHolder previewSurfaceHolder;
    private int surfaceBufferWidth;
    private int surfaceBufferHeight;
    private int previewWidth;
    private int previewHeight;
    private int densityDpi;
    private int capturedWidth;
    private int capturedHeight;
    private PreviewListener listener;
    private PreviewListener pipListener;
    private boolean ending;
    private boolean capturedContentVisible;
    private boolean pipPresentationActive;

    public interface PreviewListener {
        void onPreviewStopped(String reason);
        void onCapturedContentVisibilityChanged(boolean visible);
        void onPipPresentationChanged(boolean active);
        default void onPreviewDisplayPaused(boolean paused) { }
    }

    public final class LocalBinder extends Binder {
        public ScreenPreviewService getService() {
            return ScreenPreviewService.this;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        if (ACTION_STOP.equals(intent.getAction())) {
            stopCaptureByUser();
            return START_NOT_STICKY;
        }

        if (!ACTION_START.equals(intent.getAction())) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        // A bound service can survive stopSelf(); reset its terminal state for a new session.
        ending = false;

        try {
            Notification notification = buildNotification();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(
                        NOTIFICATION_ID,
                        notification,
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }

            int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
            Intent resultData;
            if (Build.VERSION.SDK_INT >= 33) {
                resultData = intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class);
            } else {
                //noinspection deprecation
                resultData = intent.getParcelableExtra(EXTRA_RESULT_DATA);
            }

            if (resultCode != Activity.RESULT_OK || resultData == null) {
                finishSession("Android did not provide screen-capture permission.");
                return START_NOT_STICKY;
            }

            MediaProjectionManager manager =
                    (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(resultCode, resultData);
            if (projection == null) {
                finishSession("Android could not create the capture session.");
                return START_NOT_STICKY;
            }

            capturedContentVisible = true;
            projection.registerCallback(new MediaProjection.Callback() {
                @Override
                public void onStop() {
                    finishSession("Screen sharing was stopped by Android or the user.");
                }

                @Override
                public void onCapturedContentResize(int width, int height) {
                    if (width <= 0 || height <= 0 || ending) return;
                    capturedWidth = width;
                    capturedHeight = height;
                    resizeVirtualDisplayForCapturedWindow();
                }

                @Override
                public void onCapturedContentVisibilityChanged(boolean isVisible) {
                    capturedContentVisible = isVisible;
                    notifyCapturedContentVisibility(isVisible);
                }
            }, mainHandler);

            createVirtualDisplayIfReady();
        } catch (RuntimeException exception) {
            finishSession("Android refused to start the screen preview: " + exception.getClass().getSimpleName());
        }

        return START_NOT_STICKY;
    }

    public void setListener(PreviewListener listener) {
        this.listener = listener;
    }

    public void setPipListener(PreviewListener listener) {
        this.pipListener = listener;
    }

    private void notifyDisplayPaused(boolean paused) {
        PreviewListener dashboard = listener;
        PreviewListener floating = pipListener;
        if (dashboard != null) {
            mainHandler.post(() -> dashboard.onPreviewDisplayPaused(paused));
        }
        if (floating != null) {
            mainHandler.post(() -> floating.onPreviewDisplayPaused(paused));
        }
    }

    private void notifyCapturedContentVisibility(boolean visible) {
        PreviewListener dashboard = listener;
        PreviewListener floating = pipListener;
        if (dashboard != null) {
            mainHandler.post(() -> dashboard.onCapturedContentVisibilityChanged(visible));
        }
        if (floating != null) {
            mainHandler.post(() -> floating.onCapturedContentVisibilityChanged(visible));
        }
    }

    public boolean isProjectionActive() {
        return projection != null && !ending;
    }

    public boolean isCapturedContentVisible() {
        return projection != null && !ending && capturedContentVisible;
    }

    public boolean isPipPresentationActive() {
        return pipPresentationActive;
    }

    public void setPipPresentationActive(boolean active) {
        if (pipPresentationActive == active) return;
        pipPresentationActive = active;
        PreviewListener current = listener;
        if (current != null) {
            mainHandler.post(() -> current.onPipPresentationChanged(active));
        }
    }

    public void attachPreviewSurface(SurfaceHolder holder, int width, int height, int density) {
        if (holder == null || ending) return;

        previewSurfaceHolder = holder;
        previewWidth = Math.max(1, width);
        previewHeight = Math.max(1, height);
        densityDpi = Math.max(1, density);
        updatePreviewSurfaceBufferSize();
        previewSurface = holder.getSurface();
        if (previewSurface == null || !previewSurface.isValid()) return;
        createVirtualDisplayIfReady();
    }

    public void detachPreviewSurface(SurfaceHolder owner) {
        // An older Activity can receive surfaceDestroyed after a new preview
        // Activity has already attached. Never detach the newer owner's surface.
        if (owner == null || previewSurfaceHolder != owner) return;
        previewSurface = null;
        previewSurfaceHolder = null;
        surfaceBufferWidth = 0;
        surfaceBufferHeight = 0;
        if (virtualDisplay != null) {
            virtualDisplay.setSurface(null);
        }
    }

    public int getCapturedWidth() {
        return capturedWidth > 0 ? capturedWidth : previewWidth;
    }

    public int getCapturedHeight() {
        return capturedHeight > 0 ? capturedHeight : previewHeight;
    }

    private void createVirtualDisplayIfReady() {
        if (projection == null || ending) return;
        if (previewSurfaceHolder != null) {
            updatePreviewSurfaceBufferSize();
            previewSurface = previewSurfaceHolder.getSurface();
        }
        if (previewSurface == null || !previewSurface.isValid()) return;

        try {
            if (virtualDisplay == null) {
                int initialWidth = capturedWidth > 0 ? capturedWidth : previewWidth;
                int initialHeight = capturedHeight > 0 ? capturedHeight : previewHeight;
                updatePreviewSurfaceBufferSize();
                previewSurface = previewSurfaceHolder != null
                        ? previewSurfaceHolder.getSurface() : previewSurface;
                if (previewSurface == null || !previewSurface.isValid()) return;
                virtualDisplay = projection.createVirtualDisplay(
                        "RMUL selected-app preview",
                        initialWidth,
                        initialHeight,
                        densityDpi,
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                        previewSurface,
                        new VirtualDisplay.Callback() {
                            @Override
                            public void onPaused() {
                                notifyDisplayPaused(true);
                            }

                            @Override
                            public void onResumed() {
                                notifyDisplayPaused(false);
                            }

                            @Override
                            public void onStopped() {
                                notifyDisplayPaused(true);
                            }
                        },
                        mainHandler);
            } else {
                int width = capturedWidth > 0 ? capturedWidth : previewWidth;
                int height = capturedHeight > 0 ? capturedHeight : previewHeight;
                virtualDisplay.resize(width, height, densityDpi);
                virtualDisplay.setSurface(previewSurface);
            }
        } catch (SecurityException | IllegalStateException exception) {
            finishSession("Android ended the preview session.");
        }
    }

    private void resizeVirtualDisplayForCapturedWindow() {
        if (virtualDisplay == null || capturedWidth <= 0 || capturedHeight <= 0 || ending) {
            return;
        }
        try {
            // Android reports the selected app-window's real dimensions. Using the
            // preview card's small dimensions here can crop or distort the captured image.
            // Android requires the output Surface buffer to track the captured
            // region as well as resizing the VirtualDisplay itself.
            updatePreviewSurfaceBufferSize();
            if (previewSurfaceHolder != null) {
                previewSurface = previewSurfaceHolder.getSurface();
            }
            virtualDisplay.resize(capturedWidth, capturedHeight, densityDpi);
            if (previewSurface != null && previewSurface.isValid()) {
                virtualDisplay.setSurface(previewSurface);
            }
        } catch (SecurityException | IllegalStateException exception) {
            finishSession("Android could not resize the selected app-window preview.");
        }
    }

    private void updatePreviewSurfaceBufferSize() {
        if (previewSurfaceHolder == null) return;
        int width = capturedWidth > 0 ? capturedWidth : previewWidth;
        int height = capturedHeight > 0 ? capturedHeight : previewHeight;
        if (width <= 0 || height <= 0) return;
        if (width == surfaceBufferWidth && height == surfaceBufferHeight) return;
        previewSurfaceHolder.setFixedSize(width, height);
        surfaceBufferWidth = width;
        surfaceBufferHeight = height;
    }

    public void stopCaptureByUser() {
        if (ending) return;
        ending = true;
        MediaProjection current = projection;
        releaseVirtualDisplay();
        projection = null;
        if (current != null) {
            try {
                current.stop();
            } catch (RuntimeException ignored) {
                // The system may already have stopped the capture session.
            }
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        notifyStopped("Preview stopped.");
        stopSelf();
    }

    private void finishSession(String reason) {
        if (ending) return;
        ending = true;
        releaseVirtualDisplay();
        projection = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        notifyStopped(reason);
        stopSelf();
    }

    private void releaseVirtualDisplay() {
        if (virtualDisplay != null) {
            try {
                virtualDisplay.release();
            } catch (RuntimeException ignored) {
                // Display may already have been released by Android.
            }
            virtualDisplay = null;
        }
        previewSurface = null;
        surfaceBufferWidth = 0;
        surfaceBufferHeight = 0;
        capturedContentVisible = false;
        pipPresentationActive = false;
        capturedWidth = 0;
        capturedHeight = 0;
    }

    private void notifyStopped(String reason) {
        PreviewListener current = listener;
        if (current != null) {
            mainHandler.post(() -> current.onPreviewStopped(reason));
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "RMUL live preview",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Shows when RMUL is displaying an app-window preview.");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent openPendingIntent = PendingIntent.getActivity(
                this,
                7402,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stopIntent = new Intent(this, ScreenPreviewService.class)
                .setAction(ACTION_STOP);
        PendingIntent stopPendingIntent = PendingIntent.getService(
                this,
                7403,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            // Min SDK is 26; retained only for API completeness.
            builder = new Notification.Builder(this);
        }

        return builder
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("RMUL live preview is active")
                .setContentText("Preview continues while you switch apps. Use RMUL's floating preview for a visible window.")
                .setContentIntent(openPendingIntent)
                .setOngoing(true)
                .addAction(android.R.drawable.ic_media_pause, "Stop", stopPendingIntent)
                .build();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public void onDestroy() {
        if (!ending) {
            ending = true;
            releaseVirtualDisplay();
            MediaProjection current = projection;
            projection = null;
            if (current != null) {
                try {
                    current.stop();
                } catch (RuntimeException ignored) {
                    // The system may already have stopped the session.
                }
            }
            stopForeground(STOP_FOREGROUND_REMOVE);
        }
        super.onDestroy();
    }
}
