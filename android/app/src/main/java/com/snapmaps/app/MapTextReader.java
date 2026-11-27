package com.snapmaps.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

final class MapTextReader {
    private MapTextReader() { }
    static List<String> read(Context context, Uri uri) throws Exception {
        Bitmap screenshot = OcrReader.decode(context, uri, 1600);
        Bitmap crop = null;
        TextRecognizer recognizer = null;
        boolean submitted = false;
        try {
            int top = screenshot.getHeight() / 10, end = screenshot.getHeight() * 3 / 4;
            if (end <= top) throw new IllegalArgumentException("Screenshot too small");
            crop = Bitmap.createBitmap(screenshot, 0, top, screenshot.getWidth(), end - top);
            recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            Task<Text> task = recognizer.process(InputImage.fromBitmap(crop, 0));
            final Bitmap owned = crop;
            final TextRecognizer client = recognizer;
            task.addOnCompleteListener(Runnable::run, done -> { owned.recycle(); client.close(); });
            submitted = true;
            Text result = Tasks.await(task, 25, TimeUnit.SECONDS);
            List<String> lines = new ArrayList<>();
            for (Text.TextBlock block : result.getTextBlocks()) for (Text.Line line : block.getLines()) lines.add(line.getText());
            return LandmarkNames.select(lines);
        } finally {
            screenshot.recycle();
            if (!submitted) {
                if (crop != null && !crop.isRecycled()) crop.recycle();
                if (recognizer != null) recognizer.close();
            }
        }
    }
}
