package com.quizapp.net;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.awt.image.BufferedImage;
import java.util.Map;

// S8: a QR code for the phone page's address, e.g. http://10.69.126.103:8080, drawn as a black-and-white picture.
// The phone's camera app reads it and offers to open the address: no typing.
public final class QrCode {

    private static final int BLACK = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;

    private QrCode() { }

    // size = width and height in pixels. Level M: still readable if ~15% is dirty or covered (a projector, a glare).
    public static BufferedImage image(String text, int size) {
        try {
            BitMatrix bits = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 2));
            BufferedImage img = new BufferedImage(bits.getWidth(), bits.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < bits.getHeight(); y++) {
                for (int x = 0; x < bits.getWidth(); x++) {
                    img.setRGB(x, y, bits.get(x, y) ? BLACK : WHITE);
                }
            }
            return img;
        } catch (WriterException e) {
            throw new IllegalArgumentException("Cannot make a QR code for: " + text, e);
        }
    }
}
