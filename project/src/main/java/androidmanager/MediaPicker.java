package androidmanager;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.ext.SdkExtensions;
import android.provider.MediaStore;
import java.io.File;

public class MediaPicker {
    public static boolean isPhotoPickerAvailable() {
        if (Build.VERSION.SDK_INT >= 33)
            return true;
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                return SdkExtensions.getExtensionVersion(Build.VERSION_CODES.R) >= 2;
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static String mimeFor(String kind) {
        if ("image".equals(kind))
            return "image/*";
        if ("video".equals(kind))
            return "video/*";
        if ("audio".equals(kind))
            return "audio/*";
        return null;
    }

    public static boolean pick(int requestCode, String kind, int maxItems) {
        String mime = mimeFor(kind);
        boolean multiple = maxItems != 1;
        Intent intent;
        if (!"audio".equals(kind) && isPhotoPickerAvailable()) {
            intent = new Intent(MediaStore.ACTION_PICK_IMAGES);
            if (mime != null)
                intent.setType(mime);
            if (multiple) {
                int limit = maxItems <= 0 ? MediaStore.getPickImagesMaxLimit() : Math.min(maxItems, MediaStore.getPickImagesMaxLimit());
                if (limit > 1)
                    intent.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, limit);
            }
        } else {
            intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            if (mime != null) {
                intent.setType(mime);
            } else {
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{ "image/*", "video/*" });
            }
            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, multiple);
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Utils.startForResult(intent, requestCode);
    }

    public static String capture(int requestCode, String path, boolean video) {
        if (path == null || path.isEmpty())
            return "No output path";
        File file = new File(path);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists())
            parent.mkdirs();
        try {
            if (!file.exists())
                file.createNewFile();
        } catch (Exception e) {
            return e.toString();
        }
        Uri uri = ShareProvider.getUriForFile(Utils.context(), file.getAbsolutePath());
        if (uri == null)
            return "The path must be inside the app folders";
        ShareProvider.allowWrite(file.getAbsolutePath());
        Intent intent = new Intent(video ? MediaStore.ACTION_VIDEO_CAPTURE : MediaStore.ACTION_IMAGE_CAPTURE);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, uri);
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Utils.startForResult(intent, requestCode) ? "" : "No activity";
    }

    public static void finishCapture(String path) {
        ShareProvider.denyWrite(path);
    }
}
