import { useCallback, useState } from "react";
import { router, useFocusEffect, useLocalSearchParams } from "expo-router";
import { Alert, Image, ScrollView, Text, View } from "react-native";

import { Button, TextButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { LabeledBlock } from "@/components/ui/detail-row";
import { ScreenHeader } from "@/components/ui/screen-header";
import { SectionLabel } from "@/components/ui/section-label";
import { TypeBadge } from "@/components/ui/type-badge";
import { colors, radii, spacing } from "@/constants/theme";
import {
  deleteVocabularyItem,
  getVocabularyItem,
  screenshotUrl,
} from "@/integrations/remna-api";
import type { VocabularyItem } from "@/types/vocabulary";

export function VocabularyItemDetailScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const [item, setItem] = useState<VocabularyItem | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [showScreenshot, setShowScreenshot] = useState(false);

  const load = useCallback(async () => {
    if (!id) return;
    try {
      const response = await getVocabularyItem(id);
      setItem(response.item);
      setError(null);
    } catch (caught) {
      setError(
        caught instanceof Error ? caught.message : "Could not load the word.",
      );
    }
  }, [id]);

  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load]),
  );

  const remove = async () => {
    if (!item) return;
    setBusy(true);
    setError(null);
    try {
      await deleteVocabularyItem(item.id);
      router.replace("/");
    } catch (caught) {
      setError(
        caught instanceof Error ? caught.message : "Could not delete the word.",
      );
    } finally {
      setBusy(false);
    }
  };

  const confirmDelete = () => {
    Alert.alert(
      "Delete vocabulary item?",
      "Remna will delete the saved word and its screenshot.",
      [
        { text: "Cancel", style: "cancel" },
        { text: "Delete", style: "destructive", onPress: () => void remove() },
      ],
    );
  };

  if (!item) {
    return (
      <View style={{ backgroundColor: colors.background, flex: 1 }}>
        <ScreenHeader title="Saved word" />
        <View style={{ gap: 12, padding: 20 }}>
          <Card>
            <Text
              selectable
              style={{
                color: error ? colors.error : colors.muted,
                fontSize: 16,
              }}
            >
              {error ?? "Loading word…"}
            </Text>
          </Card>
          {error ? (
            <Button label="Retry" onPress={() => void load()} variant="tonal" />
          ) : null}
        </View>
      </View>
    );
  }

  const savedOn = new Intl.DateTimeFormat(undefined, {
    dateStyle: "long",
  }).format(new Date(item.createdAt));
  const subtitle = [item.pronunciation, item.partOfSpeech]
    .filter(Boolean)
    .join(" · ");

  return (
    <View style={{ backgroundColor: colors.background, flex: 1 }}>
      <ScreenHeader
        action={
          item.screenshot
            ? {
                icon: "image",
                label: showScreenshot
                  ? "Hide the screenshot"
                  : "View the original screenshot",
                onPress: () => setShowScreenshot((shown) => !shown),
              }
            : null
        }
        title="Saved word"
      />

      <ScrollView
        contentContainerStyle={{
          gap: 16,
          paddingBottom: spacing.medium,
          paddingHorizontal: 20,
          paddingTop: 2,
        }}
      >
        {showScreenshot && item.screenshot ? (
          <Image
            accessibilityLabel="Original vocabulary screenshot"
            resizeMode="contain"
            source={{
              uri: screenshotUrl(item.screenshot.url),
              headers: {
                "X-Remna-Screenshot-Token": item.screenshot.accessToken,
              },
            }}
            style={{
              backgroundColor: colors.surfaceTonal,
              borderRadius: radii.card,
              height: 300,
              width: "100%",
            }}
          />
        ) : null}

        <View style={{ gap: 10 }}>
          <TypeBadge kind="vocabulary" />
          <Text
            selectable
            style={{
              color: colors.heading,
              fontSize: 38,
              fontWeight: "700",
              letterSpacing: -1,
              lineHeight: 42,
            }}
          >
            {item.term}
          </Text>
          {subtitle ? (
            <Text selectable style={{ color: colors.muted, fontSize: 15 }}>
              {subtitle}
            </Text>
          ) : null}
        </View>

        <Card gap={16} padding={18}>
          <LabeledBlock label="Definition" size={18} value={item.definition} />
          <View style={{ backgroundColor: colors.divider, height: 1 }} />
          <LabeledBlock italic label="Example" value={item.example} />
        </Card>

        {item.sourceSentence ? (
          <View
            style={{
              backgroundColor: colors.surfaceTonal,
              borderCurve: "continuous",
              borderRadius: 20,
              gap: 6,
              padding: 16,
            }}
          >
            <SectionLabel>From this sentence</SectionLabel>
            <Text
              selectable
              style={{ color: colors.body, fontSize: 15, lineHeight: 22 }}
            >
              {item.sourceSentence}
            </Text>
          </View>
        ) : null}

        <Text selectable style={{ color: colors.muted, fontSize: 13.5 }}>
          Saved {savedOn}
        </Text>

        {error ? (
          <Text selectable style={{ color: colors.error, fontSize: 14 }}>
            {error}
          </Text>
        ) : null}
      </ScrollView>

      <View style={{ padding: 20, paddingTop: 12 }}>
        <TextButton
          disabled={busy}
          label="Delete word and screenshot"
          onPress={confirmDelete}
          tone="danger"
        />
      </View>
    </View>
  );
}
