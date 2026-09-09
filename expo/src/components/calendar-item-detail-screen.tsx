import { useCallback, useState } from "react";
import { router, useFocusEffect, useLocalSearchParams } from "expo-router";
import { Alert, Image, ScrollView, Text, View } from "react-native";

import { Button, TextButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { IconRow } from "@/components/ui/detail-row";
import { ScreenHeader } from "@/components/ui/screen-header";
import { TypeBadge } from "@/components/ui/type-badge";
import { colors, radii, spacing } from "@/constants/theme";
import {
  deleteAndroidEvent,
  openAndroidEvent,
} from "@/integrations/android-calendar";
import {
  deleteCalendarItem,
  getCalendarItem,
  screenshotUrl,
} from "@/integrations/remna-api";
import type { CalendarItem } from "@/types/calendar";

export function CalendarItemDetailScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const [item, setItem] = useState<CalendarItem | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [showScreenshot, setShowScreenshot] = useState(false);

  const load = useCallback(async () => {
    if (!id) return;
    try {
      const response = await getCalendarItem(id);
      setItem(response.item);
      setError(null);
    } catch (caught) {
      setError(
        caught instanceof Error ? caught.message : "Could not load the event.",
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
      await deleteAndroidEvent(item.androidEventId);
      await deleteCalendarItem(item.id);
      router.replace("/");
    } catch (caught) {
      setError(
        caught instanceof Error
          ? caught.message
          : "The Android event could not be deleted. The Remna item was kept.",
      );
    } finally {
      setBusy(false);
    }
  };

  const confirmDelete = () => {
    Alert.alert(
      "Delete calendar event?",
      "Remna will delete the linked Android event, saved item, and screenshot.",
      [
        { text: "Cancel", style: "cancel" },
        { text: "Delete", style: "destructive", onPress: () => void remove() },
      ],
    );
  };

  if (!item) {
    return (
      <View style={{ backgroundColor: colors.background, flex: 1 }}>
        <ScreenHeader title="Saved event" />
        <View style={{ gap: 12, padding: 20 }}>
          <Card>
            <Text
              selectable
              style={{
                color: error ? colors.error : colors.muted,
                fontSize: 16,
              }}
            >
              {error ?? "Loading event…"}
            </Text>
          </Card>
          {error ? (
            <Button label="Retry" onPress={() => void load()} variant="tonal" />
          ) : null}
        </View>
      </View>
    );
  }

  const formatDate = (value: string) =>
    new Intl.DateTimeFormat(undefined, {
      dateStyle: "full",
      timeStyle: "short",
      timeZone: item.timeZone,
    }).format(new Date(value));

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
        title="Saved event"
      />

      <ScrollView
        contentContainerStyle={{
          gap: 14,
          paddingBottom: spacing.medium,
          paddingHorizontal: 20,
          paddingTop: 2,
        }}
      >
        {showScreenshot && item.screenshot ? (
          <Image
            accessibilityLabel="Original calendar screenshot"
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
          <TypeBadge kind="calendar" />
          <Text
            selectable
            style={{
              color: colors.heading,
              fontSize: 30,
              fontWeight: "700",
              letterSpacing: -0.6,
              lineHeight: 35,
            }}
          >
            {item.title}
          </Text>
        </View>

        <Card gap={0} padding={16} style={{ paddingVertical: 4 }}>
          <IconRow
            icon="clock"
            primary={formatDate(item.startAt)}
            secondary={`Ends ${formatDate(item.endAt)}`}
          />
          <IconRow icon="timezone" primary={item.timeZone} />
          <IconRow icon="pin" primary={item.location} />
          <IconRow
            icon="bell"
            primary={
              item.reminderMinutesBeforeStart === null
                ? "No reminder"
                : `${item.reminderMinutesBeforeStart} minutes before`
            }
          />
          <IconRow icon="notes" last primary={item.notes} />
        </Card>

        {error ? (
          <Text selectable style={{ color: colors.error, fontSize: 14 }}>
            {error}
          </Text>
        ) : null}
      </ScrollView>

      <View style={{ gap: 4, padding: 20, paddingTop: 12 }}>
        <Button
          disabled={busy}
          label="Open in Android Calendar"
          onPress={() => void openAndroidEvent(item.androidEventId)}
          variant="tonal"
        />
        <TextButton
          disabled={busy}
          label="Delete event and screenshot"
          onPress={confirmDelete}
          tone="danger"
        />
      </View>
    </View>
  );
}
