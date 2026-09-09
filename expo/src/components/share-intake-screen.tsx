import { useEffect, useRef, useState } from "react";
import { router, type Href } from "expo-router";
import { useIncomingShare } from "expo-sharing";
import { ActivityIndicator, Text, View } from "react-native";

import { useAnalysisFlow } from "@/components/analysis-flow-provider";
import { Button } from "@/components/ui/button";
import { Icon } from "@/components/ui/icon";
import { colors, spacing } from "@/constants/theme";
import {
  cacheScreenshot,
  normalizeScreenshotMimeType,
} from "@/lib/screenshot-intake";

export function ShareIntakeScreen() {
  const flow = useAnalysisFlow();
  const incoming = useIncomingShare();
  const handled = useRef(false);
  const [processingError, setProcessingError] = useState<string | null>(null);
  const error = incoming.error
    ? "Remna could not read the shared image."
    : processingError;

  useEffect(() => {
    if (handled.current || incoming.isResolving) return;
    if (incoming.error) return;
    if (incoming.resolvedSharedPayloads.length === 0) return;
    handled.current = true;

    void (async () => {
      const payloads = incoming.resolvedSharedPayloads;
      if (payloads.length !== 1) {
        setProcessingError("Share exactly one screenshot at a time.");
        handled.current = false;
        return;
      }
      const payload = payloads[0];
      const mimeType = normalizeScreenshotMimeType(payload.contentMimeType);
      if (payload.contentType !== "image" || !payload.contentUri || !mimeType) {
        setProcessingError("Share a PNG, JPEG, or WebP screenshot.");
        handled.current = false;
        return;
      }

      try {
        const pending = await cacheScreenshot({
          uri: payload.contentUri,
          mimeType,
        });
        await flow.setPendingScreenshot(pending);
        incoming.clearSharedPayloads();
        router.replace("/preview" as Href);
      } catch {
        setProcessingError("Remna could not copy the shared screenshot.");
        handled.current = false;
      }
    })();
  }, [flow, incoming]);

  return (
    <View
      style={{
        alignItems: "center",
        backgroundColor: colors.background,
        flex: 1,
        gap: spacing.large,
        justifyContent: "center",
        padding: spacing.large,
      }}
    >
      {error ? (
        <>
          <Icon color={colors.error} name="alert" size={40} />
          <Text
            selectable
            style={{
              color: colors.heading,
              fontSize: 22,
              fontWeight: "700",
              textAlign: "center",
            }}
          >
            Could not import screenshot
          </Text>
          <Text
            selectable
            style={{
              color: colors.muted,
              fontSize: 15,
              lineHeight: 22,
              textAlign: "center",
            }}
          >
            {error}
          </Text>
          <Button
            label="Back to Remna"
            onPress={() => router.replace("/")}
            variant="tonal"
          />
        </>
      ) : (
        <>
          <ActivityIndicator color={colors.primary} size="large" />
          <Text
            selectable
            style={{
              color: colors.heading,
              fontSize: 20,
              fontWeight: "700",
              textAlign: "center",
            }}
          >
            Preparing your screenshot…
          </Text>
        </>
      )}
    </View>
  );
}
