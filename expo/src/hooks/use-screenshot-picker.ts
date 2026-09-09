import { useCallback, useState } from "react";
import { router, type Href } from "expo-router";
import * as ImagePicker from "expo-image-picker";

import { useAnalysisFlow } from "@/components/analysis-flow-provider";
import {
  cacheScreenshot,
  normalizeScreenshotMimeType,
} from "@/lib/screenshot-intake";

/** Picking a screenshot always ends on the preview screen, never in analysis. */
export function useScreenshotPicker() {
  const flow = useAnalysisFlow();
  const [error, setError] = useState<string | null>(null);

  const choose = useCallback(async () => {
    setError(null);
    const result = await ImagePicker.launchImageLibraryAsync({
      mediaTypes: ["images"],
      allowsMultipleSelection: false,
      quality: 1,
    });
    if (result.canceled) return;

    const asset = result.assets[0];
    const mimeType = normalizeScreenshotMimeType(asset.mimeType);
    if (!mimeType) {
      setError("Choose a PNG, JPEG, or WebP screenshot.");
      return;
    }
    const pending = await cacheScreenshot({ uri: asset.uri, mimeType });
    await flow.setPendingScreenshot(pending);
    router.push("/preview" as Href);
  }, [flow]);

  return { choose, error };
}
