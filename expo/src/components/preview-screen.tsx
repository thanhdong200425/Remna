import { useEffect, useState } from "react";
import { router, type Href } from "expo-router";
import { Image, ScrollView, Text } from "react-native";

import { useCalendarFlow } from "@/components/calendar-flow-provider";
import { Card } from "@/components/ui/card";
import { PrimaryButton } from "@/components/ui/primary-button";
import { colors, spacing } from "@/constants/theme";

export function PreviewScreen() {
  const flow = useCalendarFlow();
  const [analyzing, setAnalyzing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!flow.pendingScreenshot) router.replace("/");
  }, [flow.pendingScreenshot]);

  if (!flow.pendingScreenshot) return null;

  const analyze = async () => {
    setAnalyzing(true);
    setError(null);
    try {
      const result = await flow.analyze();
      if (result.item) {
        router.replace(`/item/${result.item.id}` as Href);
      } else {
        router.replace("/draft" as Href);
      }
    } catch (caught) {
      console.error(caught);
      setError(caught instanceof Error ? caught.message : "Analysis failed.");
    } finally {
      setAnalyzing(false);
    }
  };

  const cancel = async () => {
    try {
      await flow.reject();
    } finally {
      router.replace("/");
    }
  };

  return (
    <ScrollView
      contentInsetAdjustmentBehavior="automatic"
      style={{ backgroundColor: colors.background }}
      contentContainerStyle={{ gap: spacing.large, padding: spacing.large }}
    >
      <Card>
        <Text
          selectable
          style={{ color: colors.heading, fontSize: 23, fontWeight: "800" }}
        >
          Review before upload
        </Text>
        <Text
          selectable
          style={{ color: colors.muted, fontSize: 15, lineHeight: 22 }}
        >
          This image stays on your device until you confirm. Remna uploads only
          this screenshot.
        </Text>
        <Image
          accessibilityLabel="Screenshot preview"
          resizeMode="contain"
          source={{ uri: flow.pendingScreenshot.uri }}
          style={{
            aspectRatio: 0.56,
            backgroundColor: "#EFEAF5",
            borderRadius: 18,
            width: "100%",
          }}
        />
        {error ? (
          <Text selectable style={{ color: colors.error, fontSize: 14 }}>
            {error}
          </Text>
        ) : null}
        <PrimaryButton loading={analyzing} onPress={() => void analyze()}>
          {error ? "Retry analysis" : "Upload and analyze"}
        </PrimaryButton>
        <PrimaryButton
          disabled={analyzing}
          onPress={() => void cancel()}
          tone="secondary"
        >
          Cancel
        </PrimaryButton>
      </Card>
    </ScrollView>
  );
}
