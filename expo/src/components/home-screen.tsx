import { useCallback, useState } from "react";
import { Link, router, useFocusEffect, type Href } from "expo-router";
import * as ImagePicker from "expo-image-picker";
import {
  Pressable,
  RefreshControl,
  ScrollView,
  Text,
  View,
} from "react-native";

import { useCalendarFlow } from "@/components/calendar-flow-provider";
import { Card } from "@/components/ui/card";
import { PrimaryButton } from "@/components/ui/primary-button";
import { colors, spacing } from "@/constants/theme";
import { listCalendarItems } from "@/integrations/remna-api";
import {
  cacheScreenshot,
  normalizeScreenshotMimeType,
} from "@/lib/screenshot-intake";
import type { CalendarItem } from "@/types/calendar";

export function HomeScreen() {
  const flow = useCalendarFlow();
  const [items, setItems] = useState<CalendarItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const response = await listCalendarItems();
      setItems(response.map((entry) => entry.item));
      setError(null);
    } catch (caught) {
      setError(
        caught instanceof Error
          ? caught.message
          : "Could not load saved items.",
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load]),
  );

  const chooseScreenshot = async () => {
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
    const pending = await cacheScreenshot({
      uri: asset.uri,
      mimeType,
    });
    await flow.setPendingScreenshot(pending);
    router.push("/preview" as Href);
  };

  return (
    <ScrollView
      contentInsetAdjustmentBehavior="automatic"
      refreshControl={
        <RefreshControl refreshing={loading} onRefresh={() => void load()} />
      }
      style={{ backgroundColor: colors.background }}
      contentContainerStyle={{ gap: spacing.large, padding: spacing.large }}
    >
      <Card>
        <Text
          selectable
          style={{ color: colors.primary, fontSize: 13, fontWeight: "800" }}
        >
          CALENDAR SCREENSHOTS
        </Text>
        <Text
          selectable
          style={{ color: colors.heading, fontSize: 28, fontWeight: "800" }}
        >
          Turn a screenshot into an event.
        </Text>
        <Text
          selectable
          style={{ color: colors.muted, fontSize: 16, lineHeight: 23 }}
        >
          Share a screenshot to Remna, or choose one here. You review every
          field before anything is added to your calendar.
        </Text>
        <PrimaryButton onPress={() => void chooseScreenshot()}>
          Choose screenshot
        </PrimaryButton>
        {flow.pendingScreenshot ? (
          <PrimaryButton
            onPress={() =>
              router.push((flow.analysis ? "/draft" : "/preview") as Href)
            }
            tone="secondary"
          >
            Resume current draft
          </PrimaryButton>
        ) : null}
      </Card>

      {error ? (
        <Text selectable style={{ color: colors.error, fontSize: 14 }}>
          {error}
        </Text>
      ) : null}

      <View style={{ gap: spacing.medium }}>
        <Text
          selectable
          style={{ color: colors.heading, fontSize: 20, fontWeight: "800" }}
        >
          Saved events
        </Text>
        {!loading && items.length === 0 ? (
          <Card>
            <Text selectable style={{ color: colors.muted, fontSize: 16 }}>
              Your confirmed events will appear here.
            </Text>
          </Card>
        ) : null}
        {items.map((item) => (
          <Link key={item.id} href={`/item/${item.id}` as Href} asChild>
            <Pressable>
              <Card>
                <Text
                  selectable
                  style={{
                    color: colors.heading,
                    fontSize: 18,
                    fontWeight: "700",
                  }}
                >
                  {item.title}
                </Text>
                <Text selectable style={{ color: colors.muted, fontSize: 14 }}>
                  {new Intl.DateTimeFormat(undefined, {
                    dateStyle: "medium",
                    timeStyle: "short",
                    timeZone: item.timeZone,
                  }).format(new Date(item.startAt))}
                </Text>
              </Card>
            </Pressable>
          </Link>
        ))}
      </View>
    </ScrollView>
  );
}
