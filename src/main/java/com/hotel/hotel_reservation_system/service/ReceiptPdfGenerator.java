package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.payment.ReceiptResponse;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class ReceiptPdfGenerator {

    private static final Charset PDF_CHARSET = StandardCharsets.ISO_8859_1;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public byte[] generate(ReceiptResponse receipt) {
        byte[] content = buildContentStream(receipt).getBytes(PDF_CHARSET);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        int[] offsets = new int[7];

        write(output, "%PDF-1.4\n");
        offsets[0] = output.size();
        writeObject(output, 1, "<< /Type /Catalog /Pages 2 0 R >>");
        offsets[1] = output.size();
        writeObject(output, 2, "<< /Type /Pages /Kids [3 0 R] /Count 1 >>");
        offsets[2] = output.size();
        writeObject(output, 3, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                + "/Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 6 0 R >>");
        offsets[3] = output.size();
        writeObject(output, 4, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        offsets[4] = output.size();
        writeObject(output, 5, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>");
        offsets[5] = output.size();
        writeStream(output, 6, content);
        offsets[6] = output.size();
        writeObject(output, 7, "<< /Title (" + escape(ascii("Receipt " + value(receipt.getReceiptNumber())))
                + ") /Author (" + escape(ascii(value(receipt.getHotelName())))
                + ") /Creator (Hotel Reservation System) >>");

        int xrefOffset = output.size();
        StringBuilder xref = new StringBuilder("xref\n0 8\n0000000000 65535 f \n");
        for (int offset : offsets) {
            xref.append(String.format(Locale.ROOT, "%010d 00000 n \n", offset));
        }
        write(output, xref.toString());
        write(output, "trailer\n<< /Size 8 /Root 1 0 R /Info 7 0 R >>\nstartxref\n"
                + xrefOffset + "\n%%EOF\n");
        return output.toByteArray();
    }

    private String buildContentStream(ReceiptResponse receipt) {
        StringBuilder stream = new StringBuilder();
        String hotelName = fit(value(receipt.getHotelName()), 38);

        rect(stream, 0, 742, 595, 100, "0.08 0.20 0.34");
        text(stream, 45, 806, "F2", 22, hotelName, "1 1 1");
        text(stream, 45, 780, "F1", 11, "Official payment receipt", "0.83 0.89 0.96");
        text(stream, 45, 758, "F2", 12, "PAYMENT RECEIPT", "1 1 1");
        text(stream, 395, 806, "F1", 9, "RECEIPT NO.", "0.83 0.89 0.96");
        text(stream, 395, 785, "F2", 11, fit(value(receipt.getReceiptNumber()), 28), "1 1 1");

        line(stream, 45, 720, 550, 720);
        text(stream, 45, 690, "F1", 9, "BILLING / RESERVATION", "0.38 0.44 0.50");
        text(stream, 45, 664, "F2", 13, fit(value(receipt.getBookingReference()), 42), "0.08 0.20 0.34");
        text(stream, 45, 644, "F1", 10, fit(address(receipt), 70), "0.30 0.36 0.42");

        rect(stream, 45, 515, 505, 100, "0.95 0.97 0.99");
        text(stream, 60, 595, "F1", 9, "PAID AMOUNT", "0.38 0.44 0.50");
        text(stream, 60, 558, "F2", 22,
                amount(receipt.getAmount()) + " " + value(receipt.getCurrency()), "0.08 0.20 0.34");
        text(stream, 385, 595, "F1", 9, "PAYMENT STATUS", "0.38 0.44 0.50");
        text(stream, 385, 558, "F2", 13, value(receipt.getPaymentStatus()), statusColor(receipt));

        text(stream, 45, 485, "F2", 11, "PAYMENT DETAILS", "0.08 0.20 0.34");
        line(stream, 45, 475, 550, 475);
        row(stream, 450, "Payment method", fit(value(receipt.getPaymentMethod()), 42));
        row(stream, 420, "Transaction reference", fit(value(receipt.getTransactionReference()), 42));
        row(stream, 390, "Transaction date", date(receipt.getTransactionDate()));
        row(stream, 360, "Receipt generated", date(receipt.getGeneratedAt()));

        text(stream, 45, 310, "F2", 11, "HOTEL CONTACT", "0.08 0.20 0.34");
        line(stream, 45, 300, 550, 300);
        row(stream, 275, "Phone", fit(value(receipt.getHotelPhone()), 42));
        row(stream, 245, "Email", fit(value(receipt.getHotelEmail()), 42));

        if (receipt.isSimulated()) {
            rect(stream, 45, 155, 505, 45, "1.00 0.96 0.85");
            text(stream, 60, 184, "F2", 10, "SIMULATED TRANSACTION", "0.55 0.38 0.05");
            text(stream, 60, 168, "F1", 9,
                    "No real payment gateway or card data is involved.", "0.55 0.38 0.05");
        } else {
            text(stream, 45, 178, "F1", 10,
                    "This receipt confirms the payment recorded by the hotel.", "0.38 0.44 0.50");
        }

        line(stream, 45, 120, 550, 120);
        text(stream, 45, 100, "F1", 8,
                "Generated " + date(receipt.getGeneratedAt()) + " | " + value(receipt.getReceiptNumber()),
                "0.45 0.49 0.54");
        text(stream, 45, 82, "F1", 8, "Thank you for choosing " + fit(hotelName, 50) + ".",
                "0.45 0.49 0.54");
        return stream.append("ET\n").toString();
    }

    private void rect(StringBuilder stream, int x, int y, int width, int height, String color) {
        stream.append(color).append(" rg\n")
                .append(x).append(' ').append(y).append(' ')
                .append(width).append(' ').append(height).append(" re f\n");
    }

    private void line(StringBuilder stream, int x1, int y1, int x2, int y2) {
        stream.append("0.75 0.79 0.84 RG 1 w ")
                .append(x1).append(' ').append(y1).append(" m ")
                .append(x2).append(' ').append(y2).append(" l S\n");
    }

    private void text(StringBuilder stream, int x, int y, String font, int size, String value, String color) {
        stream.append(color).append(" rg\nBT /").append(font).append(' ').append(size)
                .append(" Tf ").append(x).append(' ').append(y)
                .append(" Td (").append(escape(ascii(fit(value, 120)))).append(") Tj ET\n");
    }

    private void row(StringBuilder stream, int y, String label, String value) {
        text(stream, 45, y, "F1", 10, label, "0.38 0.44 0.50");
        text(stream, 230, y, "F2", 10, value, "0.10 0.16 0.22");
        line(stream, 45, y - 10, 550, y - 10);
    }

    private String address(ReceiptResponse receipt) {
        List<String> parts = new ArrayList<>();
        addPart(parts, receipt.getHotelAddress());
        addPart(parts, receipt.getHotelCity());
        addPart(parts, receipt.getHotelCountry());
        return parts.isEmpty() ? "-" : String.join(", ", parts);
    }

    private void addPart(List<String> parts, String value) {
        if (value != null && !value.isBlank()) {
            parts.add(value.trim());
        }
    }

    private String statusColor(ReceiptResponse receipt) {
        PaymentStatus status = receipt.getPaymentStatus();
        if (status != null && status.isCollected()) {
            return "0.05 0.45 0.31";
        }
        if (status == PaymentStatus.FAILED || status == PaymentStatus.CANCELED || status == PaymentStatus.REVERSED) {
            return "0.65 0.18 0.18";
        }
        return "0.45 0.48 0.52";
    }

    private void writeObject(ByteArrayOutputStream output, int number, String body) {
        write(output, number + " 0 obj\n" + body + "\nendobj\n");
    }

    private void writeStream(ByteArrayOutputStream output, int number, byte[] content) {
        write(output, number + " 0 obj\n<< /Length " + content.length + " >>\nstream\n");
        output.write(content, 0, content.length);
        write(output, "\nendstream\nendobj\n");
    }

    private void write(ByteArrayOutputStream output, String value) {
        byte[] bytes = value.getBytes(PDF_CHARSET);
        output.write(bytes, 0, bytes.length);
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    private String ascii(String value) {
        StringBuilder result = new StringBuilder(value.length());
        value.chars().forEach(character -> result.append(character >= 32 && character <= 126 ? (char) character : '?'));
        return result.toString();
    }

    private String fit(String value, int max) {
        String text = value(value);
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }

    private String value(Object value) {
        return value == null ? "-" : String.valueOf(value);
    }

    private String amount(BigDecimal amount) {
        return amount == null ? "-" : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String date(LocalDateTime value) {
        return value == null ? "-" : DATE_FORMAT.format(value);
    }
}
