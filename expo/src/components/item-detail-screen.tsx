import { useCallback, useState } from "react";
import { router, useFocusEffect, useLocalSearchParams } from "expo-router";
import { Alert, Image, ScrollView, Text, View } from "react-native";

import { Card } from "@/components/ui/card";
import { PrimaryButton } from "@/components/ui/primary-button";
import { colors, spacing } from "@/constants/theme";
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

function DetailRow({ label, value }: { label: string; value: string | null }) {
  if (!value) return null;
  return (
    <View style={{ gap: 4 }}>
      <Text
        selectable
        style={{ color: colors.muted, fontSize: 13, fontWeight: "700" }}
      >
        {label.toUpperCase()}
      </Text>
      <Text
        selectable
        style={{ color: colors.heading, fontSize: 16, lineHeight: 23 }}
      >
        {value}
      </Text>
    </View>
  );
}

export function ItemDetailScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const [item, setItem] = useState<CalendarItem | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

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
      <ScrollView
        contentInsetAdjustmentBehavior="automatic"
        style={{ backgroundColor: colors.background }}
        contentContainerStyle={{
          flexGrow: 1,
          justifyContent: "center",
          padding: spacing.large,
        }}
      >
        <Card>
          <Text
            selectable
            style={{ color: error ? colors.error : colors.muted, fontSize: 16 }}
          >
            {error ?? "Loading event…"}
          </Text>
          {error ? (
            <PrimaryButton onPress={() => void load()} tone="secondary">
              Retry
            </PrimaryButton>
          ) : null}
        </Card>
      </ScrollView>
    );
  }

  const formatDate = (value: string) =>
    new Intl.DateTimeFormat(undefined, {
      dateStyle: "full",
      timeStyle: "short",
      timeZone: item.timeZone,
    }).format(new Date(value));

  return (
    <ScrollView
      contentInsetAdjustmentBehavior="automatic"
      style={{ backgroundColor: colors.background }}
      contentContainerStyle={{ gap: spacing.large, padding: spacing.large }}
    >
      {item.screenshot ? (
        <Card>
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
              aspectRatio: 0.56,
              backgroundColor: "#EFEAF5",
              borderRadius: 18,
              width: "100%",
            }}
          />
        </Card>
      ) : null}
      <Card>
        <Text
          selectable
          style={{ color: colors.heading, fontSize: 26, fontWeight: "800" }}
        >
          {item.title}
        </Text>
        <DetailRow label="Starts" value={formatDate(item.startAt)} />
        <DetailRow label="Ends" value={formatDate(item.endAt)} />
        <DetailRow label="Timezone" value={item.timeZone} />
        <DetailRow label="Location" value={item.location} />
        <DetailRow label="Notes" value={item.notes} />
        <DetailRow
          label="Reminder"
          value={
            item.reminderMinutesBeforeStart === null
              ? "No reminder"
              : `${item.reminderMinutesBeforeStart} minutes before`
          }
        />
      </Card>
      {error ? (
        <Text selectable style={{ color: colors.error, fontSize: 14 }}>
          {error}
        </Text>
      ) : null}
      <PrimaryButton
        disabled={busy}
        onPress={() => void openAndroidEvent(item.androidEventId)}
        tone="secondary"
      >
        Open in Android Calendar
      </PrimaryButton>
      <PrimaryButton disabled={busy} onPress={confirmDelete} tone="danger">
        Delete event and screenshot
      </PrimaryButton>
    </ScrollView>
  );
}
