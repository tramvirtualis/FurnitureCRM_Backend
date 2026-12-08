package com.mocan.crm.product;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Optional;

/**
 * Định dạng ảnh nhận lưu. Nhận dạng theo vài byte đầu file, không tin tên file hay Content-Type
 * trình duyệt gửi (đổi đuôi .png cho file khác là qua được hai thứ đó).
 */
enum ImageFormat {

	JPEG("jpg", "image/jpeg"),
	PNG("png", "image/png"),
	WEBP("webp", "image/webp");

	// Số byte đầu cần đọc để nhận dạng mọi định dạng trên
	static final int HEADER_LENGTH = 12;

	private static final byte[] JPEG_MAGIC = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };
	private static final byte[] PNG_MAGIC = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' };
	private static final byte[] RIFF = { 'R', 'I', 'F', 'F' };
	private static final byte[] WEBP_MAGIC = { 'W', 'E', 'B', 'P' };

	private final String extension;
	private final String contentType;

	ImageFormat(String extension, String contentType) {
		this.extension = extension;
		this.contentType = contentType;
	}

	String extension() {
		return extension;
	}

	String contentType() {
		return contentType;
	}

	// Stream phải hỗ trợ mark/reset: đọc xong phần đầu thì trả về vị trí cũ để ghi cả file
	static Optional<ImageFormat> detect(InputStream in) throws IOException {
		in.mark(HEADER_LENGTH);
		byte[] head = in.readNBytes(HEADER_LENGTH);
		in.reset();
		if (startsWith(head, 0, JPEG_MAGIC)) {
			return Optional.of(JPEG);
		}
		if (startsWith(head, 0, PNG_MAGIC)) {
			return Optional.of(PNG);
		}
		if (startsWith(head, 0, RIFF) && startsWith(head, 8, WEBP_MAGIC)) {
			return Optional.of(WEBP);
		}
		return Optional.empty();
	}

	static Optional<ImageFormat> ofExtension(String extension) {
		return Arrays.stream(values()).filter(f -> f.extension.equals(extension)).findFirst();
	}

	private static boolean startsWith(byte[] head, int offset, byte[] magic) {
		if (head.length < offset + magic.length) {
			return false;
		}
		return Arrays.equals(head, offset, offset + magic.length, magic, 0, magic.length);
	}

}
