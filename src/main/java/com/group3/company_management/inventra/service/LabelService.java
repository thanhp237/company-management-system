package com.group3.company_management.inventra.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.oned.Code128Writer;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Sinh ảnh PNG cho tem: Code128 cho hàng hoá, QR cho kho và lô.
 * Chỉ vẽ chuỗi mã (ASCII) dưới ảnh; tên tiếng Việt được in bằng HTML trên trang in để không phụ thuộc font máy chủ.
 */
@Service
public class LabelService {

    private static final int CAPTION_HEIGHT = 34;

    public byte[] code128(String content) {
        requireAscii(content);
        try {
            BitMatrix matrix = new Code128Writer().encode(content, BarcodeFormat.CODE_128, 0, 120,
                    Map.of(EncodeHintType.MARGIN, 10));
            // phóng mỗi module lên 2px để máy quét đọc tốt khi in
            BufferedImage bars = scale(MatrixToImageWriter.toBufferedImage(matrix), 2, 1);
            return png(withCaption(bars, content));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Không tạo được mã vạch: " + exception.getMessage(), exception);
        }
    }

    public byte[] qr(String content) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 260, 260, Map.of(
                    EncodeHintType.MARGIN, 1,
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                    EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name()));
            return png(withCaption(MatrixToImageWriter.toBufferedImage(matrix), content));
        } catch (WriterException exception) {
            throw new IllegalArgumentException("Không tạo được mã QR", exception);
        }
    }

    private static void requireAscii(String content) {
        if (content == null || !InventraCodes.BARCODE.matcher(content).matches()) {
            throw new IllegalArgumentException("Mã vạch chỉ gồm ký tự ASCII in được, không dấu cách");
        }
    }

    private static BufferedImage scale(BufferedImage source, int sx, int sy) {
        BufferedImage out = new BufferedImage(source.getWidth() * sx, source.getHeight() * sy, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(source, 0, 0, out.getWidth(), out.getHeight(), null);
        g.dispose();
        return out;
    }

    private static BufferedImage withCaption(BufferedImage code, String caption) {
        Font font = new Font(Font.MONOSPACED, Font.BOLD, 18);
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        Graphics2D pg = probe.createGraphics();
        FontMetrics metrics = pg.getFontMetrics(font);
        int textWidth = metrics.stringWidth(caption);
        pg.dispose();

        int width = Math.max(code.getWidth(), textWidth + 20);
        BufferedImage out = new BufferedImage(width, code.getHeight() + CAPTION_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.drawImage(code, (width - code.getWidth()) / 2, 0, null);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.BLACK);
        g.setFont(font);
        g.drawString(caption, (width - textWidth) / 2, code.getHeight() + 24);
        g.dispose();
        return out;
    }

    private static byte[] png(BufferedImage image) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Không ghi được ảnh PNG", exception);
        }
    }
}
