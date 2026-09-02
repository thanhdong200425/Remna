import { useEffect, useRef, useState } from "react";
import { router, type Href } from "expo-router";
import { useIncomingShare } from "expo-sharing";
import { ActivityIndicator, ScrollView, Text } from "react-native";

import { useCalendarFlow } from "@/components/calendar-flow-provider";
import { Card } from "@/components/ui/card";
import { PrimaryButton } from "@/components/ui/primary-button";
import { colors, spacing } from "@/constants/theme";
import {
  cacheScreenshot,
  normalizeScreenshotMimeType,
} from "@/lib/screenshot-intake";

export function ShareIntakeScreen() {
  const flow = useCalendarFlow();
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
    <ScrollView
      contentInsetAdjustmentBehavior="automatic"
      style={{ backgroundColor: colors.background }}
      contentContainerStyle={{
        flexGrow: 1,
        justifyContent: "center",
        gap: spacing.large,
        padding: spacing.large,
      }}
    >
      <Card>
        {error ? (
          <>
            <Text
              selectable
              style={{ color: colors.error, fontSize: 20, fontWeight: "800" }}
            >
              Could not import screenshot
            </Text>
            <Text selectable style={{ color: colors.muted, fontSize: 16 }}>
              {error}
            </Text>
            <PrimaryButton onPress={() => router.replace("/")} tone="secondary">
              Back to Remna
            </PrimaryButton>
          </>
        ) : (
          <>
            <ActivityIndicator color={colors.primary} size="large" />
            <Text
              selectable
              style={{
                color: colors.heading,
                fontSize: 20,
                fontWeight: "800",
                textAlign: "center",
              }}
            >
              Preparing your screenshot…
            </Text>
          </>
        )}
      </Card>
    </ScrollView>
  );
}
