import { useEffect, useState } from "react";
import { router, usePathname, type Href } from "expo-router";
import {
  Animated,
  Easing,
  Image,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from "react-native";

import { useAnalysisFlow } from "@/components/analysis-flow-provider";
import { ActionRow, Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { EmptyState } from "@/components/ui/empty-state";
import { Icon } from "@/components/ui/icon";
import { ScreenHeader } from "@/components/ui/screen-header";
import { colors, radii, spacing } from "@/constants/theme";
import { ApiError } from "@/integrations/remna-api";
import { useScreenshotPicker } from "@/hooks/use-screenshot-picker";

const IMAGE_HEIGHT = 356;

/** A sweep over the screenshot, so the wait reads as "Remna is reading this". */
function ScanOverlay() {
  const [offset] = useState(() => new Animated.Value(0));

  useEffect(() => {
    const sweep = Animated.loop(
      Animated.sequence([
        Animated.timing(offset, {
          toValue: 1,
          duration: 1900,
          easing: Easing.inOut(Easing.ease),
          useNativeDriver: true,
        }),
        Animated.timing(offset, {
          toValue: 0,
          duration: 1900,
          easing: Easing.inOut(Easing.ease),
          useNativeDriver: true,
        }),
      ]),
    );
    sweep.start();
    return () => sweep.stop();
  }, [offset]);

  return (
    <View pointerEvents="none" style={StyleSheet.absoluteFill}>
      <View
        style={[
          StyleSheet.absoluteFill,
          { backgroundColor: "rgba(19, 22, 40, 0.42)" },
        ]}
      />
      <Animated.View
        style={{
          backgroundColor: "#B9BEF5",
          height: 3,
          left: 0,
          position: "absolute",
          right: 0,
          top: 0,
          transform: [
            {
              translateY: offset.interpolate({
                inputRange: [0, 1],
                outputRange: [8, IMAGE_HEIGHT - 12],
              }),
            },
          ],
        }}
      />
    </View>
  );
}

function SkeletonCard() {
  const [pulse] = useState(() => new Animated.Value(0.45));

  useEffect(() => {
    const breathe = Animated.loop(
      Animated.sequence([
        Animated.timing(pulse, {
          toValue: 0.9,
          duration: 700,
          easing: Easing.inOut(Easing.ease),
          useNativeDriver: true,
        }),
        Animated.timing(pulse, {
          toValue: 0.45,
          duration: 700,
          easing: Easing.inOut(Easing.ease),
          useNativeDriver: true,
        }),
      ]),
    );
    breathe.start();
    return () => breathe.stop();
  }, [pulse]);

  const bar = (width: number | string, height: number) => (
    <Animated.View
      style={{
        backgroundColor: "#DCDFEA",
        borderRadius: 999,
        height,
        opacity: pulse,
        width: width as number,
      }}
    />
  );

  return (
    <Card gap={10}>
      {bar(84, 10)}
      {bar(210, 18)}
      <View style={{ flexDirection: "row", gap: spacing.small }}>
        <Animated.View
          style={{
            backgroundColor: colors.fieldFill,
            borderRadius: 12,
            flex: 1,
            height: 40,
            opacity: pulse,
          }}
        />
        <Animated.View
          style={{
            backgroundColor: colors.fieldFill,
            borderRadius: 12,
            height: 40,
            opacity: pulse,
            width: 116,
          }}
        />
      </View>
    </Card>
  );
}

export function PreviewScreen() {
  const flow = useAnalysisFlow();
  const picker = useScreenshotPicker();
  const pathname = usePathname();
  const [analyzing, setAnalyzing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [unsupported, setUnsupported] = useState<string | null>(null);

  useEffect(() => {
    // A finished analysis clears the pending screenshot on its way to the draft
    // or to an existing item, so this guard must not fire once that navigation
    // has started — it would race it and land the user back home.
    if (pathname !== "/preview") return;
    if (!flow.pendingScreenshot) router.replace("/");
  }, [flow.pendingScreenshot, pathname]);

  if (!flow.pendingScreenshot) return null;

  const analyze = async () => {
    setAnalyzing(true);
    setError(null);
    setUnsupported(null);
    try {
      const result = await flow.analyze();
      if (result.item) {
        const path =
          result.item.kind === "calendar"
            ? `/calendar-item/${result.item.item.id}`
            : `/vocabulary-item/${result.item.item.id}`;
        router.replace(path as Href);
      } else {
        // A vocabulary screenshot needs its word chosen before there is a card.
        router.replace(
          (result.draft?.kind === "vocabulary"
            ? "/choose-word"
            : "/draft") as Href,
        );
      }
    } catch (caught) {
      // The backend deletes the upload before reporting an unsupported
      // screenshot, so this is an end state rather than something to retry.
      if (
        caught instanceof ApiError &&
        (caught.code === "UNSUPPORTED_SCREENSHOT" ||
          caught.code === "UNREADABLE_SCREENSHOT")
      ) {
        setUnsupported(caught.message);
      } else {
        setError(caught instanceof Error ? caught.message : "Analysis failed.");
      }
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

  if (unsupported) {
    return (
      <View style={{ backgroundColor: colors.background, flex: 1 }}>
        <ScreenHeader leading="close" onLeadingPress={() => void cancel()} />
        <View
          style={{ flex: 1, justifyContent: "center", paddingHorizontal: 34 }}
        >
          <EmptyState
            art="unsupported"
            body={unsupported}
            title="No event or word in this one"
          />
        </View>
        <View style={{ padding: 20, paddingTop: 12 }}>
          <ActionRow>
            <Button
              flex={1}
              label="Back home"
              onPress={() => void cancel()}
              variant="outlined"
            />
            <Button
              flex={1.8}
              label="Try another"
              onPress={() => void picker.choose()}
            />
          </ActionRow>
        </View>
      </View>
    );
  }

  return (
    <View style={{ backgroundColor: colors.background, flex: 1 }}>
      <ScreenHeader
        leading="close"
        onLeadingPress={() => void cancel()}
        title={analyzing ? "Analyzing" : "Review before upload"}
      />

      <ScrollView
        contentContainerStyle={{
          gap: 14,
          paddingHorizontal: 20,
          paddingTop: 2,
        }}
      >
        <Text
          selectable
          style={{ color: "#4C5170", fontSize: 14, lineHeight: 20 }}
        >
          {analyzing
            ? "Remna is asking Gemini to find one action in this screenshot."
            : "This image stays on your device until you confirm. Remna uploads only this screenshot."}
        </Text>

        <View
          style={{
            backgroundColor: colors.surfaceTonal,
            borderColor: "#D9DCE8",
            borderCurve: "continuous",
            borderRadius: radii.card,
            borderWidth: 1,
            height: IMAGE_HEIGHT,
            overflow: "hidden",
          }}
        >
          <Image
            accessibilityLabel="Screenshot preview"
            resizeMode="contain"
            source={{ uri: flow.pendingScreenshot.uri }}
            style={{ height: "100%", width: "100%" }}
          />
          {analyzing ? <ScanOverlay /> : null}
        </View>

        {analyzing ? <SkeletonCard /> : null}

        {!analyzing ? (
          <View
            style={{
              alignItems: "center",
              backgroundColor: colors.card,
              borderCurve: "continuous",
              borderRadius: 16,
              flexDirection: "row",
              gap: 10,
              padding: 12,
            }}
          >
            <Icon color={colors.success} name="lock" size={19} />
            <Text
              selectable
              style={{
                color: colors.body,
                flex: 1,
                fontSize: 13,
                lineHeight: 18,
              }}
            >
              Nothing leaves your phone until you tap analyze.
            </Text>
          </View>
        ) : null}

        {error ? (
          <Text selectable style={{ color: colors.error, fontSize: 14 }}>
            {error}
          </Text>
        ) : null}
      </ScrollView>

      <View style={{ padding: 20, paddingTop: 12 }}>
        <ActionRow>
          <Button
            disabled={analyzing}
            flex={1}
            label="Cancel"
            onPress={() => void cancel()}
            variant="outlined"
          />
          <Button
            flex={1.8}
            label={error ? "Retry" : "Analyze"}
            loading={analyzing}
            onPress={() => void analyze()}
          />
        </ActionRow>
      </View>
    </View>
  );
}
