import {
  isSupportedScreenshotMimeType,
  normalizeScreenshotMimeType,
} from "@/lib/screenshot-intake";

describe("screenshot MIME types", () => {
  it("treats image/jpg as JPEG", () => {
    expect(normalizeScreenshotMimeType("image/jpg")).toBe("image/jpeg");
    expect(isSupportedScreenshotMimeType("image/jpg")).toBe(true);
  });

  it("accepts PNG, JPEG, and WebP", () => {
    expect(normalizeScreenshotMimeType("image/png")).toBe("image/png");
    expect(normalizeScreenshotMimeType("image/jpeg")).toBe("image/jpeg");
    expect(normalizeScreenshotMimeType("image/webp")).toBe("image/webp");
  });

  it("rejects unsupported types", () => {
    expect(normalizeScreenshotMimeType("image/gif")).toBeNull();
    expect(isSupportedScreenshotMimeType("image/heic")).toBe(false);
  });
});
