package com.quizapp.net;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;

// S8: the QR code on the host screen really contains the phone address (read back with ZXing's own reader,
// like a phone camera does).
class QrCodeTest {

    @Test
    void theQrCodeReadsBackAsThePhoneAddress() throws Exception {
        String url = "http://10.69.126.103:8080";
        BufferedImage img = QrCode.image(url, 220);
        assertEquals(220, img.getWidth());
        int[] pixels = img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth());
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(
                new RGBLuminanceSource(img.getWidth(), img.getHeight(), pixels)));
        assertEquals(url, new QRCodeReader().decode(bitmap).getText());
    }
}
