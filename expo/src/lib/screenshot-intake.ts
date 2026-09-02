import * as Crypto from "expo-crypto";
import { Directory, File, Paths } from "expo-file-system";

import type { PendingScreenshot } from "@/types/calendar";

const extensionByMime = {
  "image/jpeg": "jpg",
  "image/png": "png",
  "image/webp": "webp",
} as const;

export type SupportedScreenshotMimeType = keyof typeof extensionByMime;

export function normalizeScreenshotMimeType(
  value: string | null | undefined,
): SupportedScreenshotMimeType | null {
  if (value === "image/jpeg" || value === "image/jpg") return "image/jpeg";
  if (value === "image/png" || value === "image/webp") return value;
  return null;
}

export function isSupportedScreenshotMimeType(
  value: string | null | undefined,
): boolean {
  return normalizeScreenshotMimeType(value) !== null;
}

export async function cacheScreenshot(input: {
  uri: string;
  mimeType: SupportedScreenshotMimeType;
}): Promise<PendingScreenshot> {
  const directory = new Directory(Paths.cache, "remna-calendar");
  directory.create({ idempotent: true, intermediates: true });
  const idempotencyKey = Crypto.randomUUID();
  const name = `${idempotencyKey}.${extensionByMime[input.mimeType]}`;
  const destination = new File(directory, name);
  await new File(input.uri).copy(destination);
  return {
    uri: destination.uri,
    name,
    mimeType: input.mimeType,
    idempotencyKey,
  };
}

export function deleteCachedScreenshot(uri: string | null | undefined): void {
  if (!uri) return;
  const file = new File(uri);
  if (file.exists) file.delete();
}
