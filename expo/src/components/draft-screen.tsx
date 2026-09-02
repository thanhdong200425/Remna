import { useEffect, useMemo, useState } from "react";
import { router, type Href } from "expo-router";
import { Pressable, ScrollView, Text, View } from "react-native";

import { useCalendarFlow } from "@/components/calendar-flow-provider";
import { Card } from "@/components/ui/card";
import { FormField } from "@/components/ui/form-field";
import { PrimaryButton } from "@/components/ui/primary-button";
import { colors, spacing } from "@/constants/theme";
import {
  listWritableCalendars,
  type WritableCalendar,
} from "@/integrations/android-calendar";
import {
  readSelectedCalendar,
  writeSelectedCalendar,
} from "@/lib/flow-storage";
import { validateCalendarDraft } from "@/lib/calendar-draft-validation";
import type {
  CalendarDraft,
  CalendarField,
  CalendarWarning,
  DraftAnalysis,
  ReservationDraft,
} from "@/types/calendar";

const warningCopy: Record<CalendarWarning, string> = {
  multiple_events:
    "Several events were found. Remna selected one for this draft.",
  past_start: "This event starts in the past. Confirm the date and time.",
  all_day_needs_time:
    "The screenshot shows an all-day event. Add a start time to continue.",
  recurrence_reduced_to_single:
    "Only the first occurrence will be created; recurrence is not included yet.",
};

export function DraftScreen() {
  const flow = useCalendarFlow();
  const [draft, setDraft] = useState<CalendarDraft | null>(
    flow.analysis?.draft ?? null,
  );
  const [calendars, setCalendars] = useState<WritableCalendar[] | null>(null);
  const [selectedCalendar, setSelectedCalendar] = useState<string | null>(
    readSelectedCalendar(),
  );
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!flow.analysis) router.replace("/");
  }, [flow.analysis]);

  const errors = useMemo(
    () => (draft ? validateCalendarDraft(draft) : {}),
    [draft],
  );

  if (!flow.analysis || !draft) return null;

  const needsReview = (field: CalendarField) =>
    draft.needsReviewFields.includes(field);

  const update = <K extends keyof CalendarDraft>(
    field: K,
    value: CalendarDraft[K],
  ) => {
    const next = { ...draft, [field]: value };
    setDraft(next);
    const analysis: DraftAnalysis = { ...flow.analysis!, draft: next };
    flow.updateDraft(analysis);
  };

  const loadCalendars = async () => {
    setSaving(true);
    setError(null);
    try {
      const writable = await listWritableCalendars();
      setCalendars(writable);
      if (writable.length === 0) {
        setError("No writable Android calendars are available.");
        return;
      }
      if (!writable.some((calendar) => calendar.id === selectedCalendar)) {
        setSelectedCalendar(writable[0].id);
      }
    } catch (caught) {
      setError(
        caught instanceof Error ? caught.message : "Could not load calendars.",
      );
    } finally {
      setSaving(false);
    }
  };

  const confirm = async () => {
    if (Object.values(errors).some(Boolean)) {
      setError("Complete the required calendar fields first.");
      return;
    }
    if (!flow.pendingFinalization && calendars === null) {
      await loadCalendars();
      return;
    }
    const calendarId =
      flow.pendingFinalization?.androidCalendarId ?? selectedCalendar;
    if (!calendarId) {
      setError("Choose a writable calendar.");
      return;
    }
    writeSelectedCalendar(calendarId);
    setSaving(true);
    setError(null);
    try {
      const reservation: ReservationDraft = {
        title: draft.title,
        startDate: draft.startDate,
        startTime: draft.startTime,
        endDate: draft.endDate,
        endTime: draft.endTime,
        timeZone: draft.timeZone,
        location: draft.location,
        notes: draft.notes,
        reminderMinutesBeforeStart: draft.reminderMinutesBeforeStart,
      };
      const item = await flow.confirm(calendarId, reservation);
      router.replace(`/item/${item.id}` as Href);
    } catch (caught) {
      setError(
        caught instanceof Error
          ? caught.message
          : "Could not create the event.",
      );
    } finally {
      setSaving(false);
    }
  };

  const reject = async () => {
    setSaving(true);
    try {
      await flow.reject();
      router.replace("/");
    } catch (caught) {
      setError(
        caught instanceof Error
          ? caught.message
          : "Could not discard the draft.",
      );
    } finally {
      setSaving(false);
    }
  };

  return (
    <ScrollView
      contentInsetAdjustmentBehavior="automatic"
      keyboardShouldPersistTaps="handled"
      style={{ backgroundColor: colors.background }}
      contentContainerStyle={{ gap: spacing.large, padding: spacing.large }}
    >
      <Card>
        <Text
          selectable
          style={{ color: colors.heading, fontSize: 24, fontWeight: "800" }}
        >
          Review event draft
        </Text>
        <Text
          selectable
          style={{ color: colors.muted, fontSize: 15, lineHeight: 22 }}
        >
          Gemini can make mistakes. Check every value before creating the
          Android event.
        </Text>
        {draft.warnings.map((warning) => (
          <View
            key={warning}
            style={{
              backgroundColor: colors.warningSoft,
              borderRadius: 12,
              padding: 12,
            }}
          >
            <Text selectable style={{ color: colors.warning, fontSize: 14 }}>
              {warningCopy[warning]}
            </Text>
          </View>
        ))}
      </Card>

      <Card>
        <FormField
          error={errors.title}
          label="Title"
          needsReview={needsReview("title")}
          onChangeText={(value) => update("title", value)}
          value={draft.title ?? ""}
        />
        <View style={{ flexDirection: "row", gap: spacing.small }}>
          <View style={{ flex: 1 }}>
            <FormField
              error={errors.startDate}
              label="Start date"
              needsReview={needsReview("startDate")}
              onChangeText={(value) => update("startDate", value || null)}
              placeholder="YYYY-MM-DD"
              value={draft.startDate ?? ""}
            />
          </View>
          <View style={{ flex: 1 }}>
            <FormField
              error={errors.startTime}
              label="Start time"
              needsReview={needsReview("startTime")}
              onChangeText={(value) => update("startTime", value || null)}
              placeholder="HH:mm"
              value={draft.startTime ?? ""}
            />
          </View>
        </View>
        <View style={{ flexDirection: "row", gap: spacing.small }}>
          <View style={{ flex: 1 }}>
            <FormField
              error={errors.endDate}
              label="End date"
              needsReview={needsReview("endDate")}
              onChangeText={(value) => update("endDate", value || null)}
              placeholder="YYYY-MM-DD"
              value={draft.endDate ?? ""}
            />
          </View>
          <View style={{ flex: 1 }}>
            <FormField
              error={errors.endTime}
              label="End time"
              needsReview={needsReview("endTime")}
              onChangeText={(value) => update("endTime", value || null)}
              placeholder="HH:mm"
              value={draft.endTime ?? ""}
            />
          </View>
        </View>
        <FormField
          error={errors.timeZone}
          label="Timezone"
          needsReview={needsReview("timeZone")}
          onChangeText={(value) => update("timeZone", value)}
          placeholder="Asia/Ho_Chi_Minh"
          value={draft.timeZone}
        />
        <FormField
          error={errors.location}
          label="Location"
          needsReview={needsReview("location")}
          onChangeText={(value) => update("location", value || null)}
          value={draft.location ?? ""}
        />
        <FormField
          error={errors.reminderMinutesBeforeStart}
          keyboardType="number-pad"
          label="Reminder minutes before"
          needsReview={needsReview("reminderMinutesBeforeStart")}
          onChangeText={(value) =>
            update(
              "reminderMinutesBeforeStart",
              value === "" ? null : Number.parseInt(value, 10),
            )
          }
          placeholder="No reminder"
          value={draft.reminderMinutesBeforeStart?.toString() ?? ""}
        />
        <FormField
          error={errors.notes}
          label="Notes"
          multiline
          needsReview={needsReview("notes")}
          onChangeText={(value) => update("notes", value || null)}
          value={draft.notes ?? ""}
        />
      </Card>

      {calendars ? (
        <Card>
          <Text
            selectable
            style={{ color: colors.heading, fontSize: 18, fontWeight: "800" }}
          >
            Add to calendar
          </Text>
          {calendars.map((calendar) => {
            const selected = calendar.id === selectedCalendar;
            return (
              <Pressable
                accessibilityRole="radio"
                accessibilityState={{ selected }}
                key={calendar.id}
                onPress={() => setSelectedCalendar(calendar.id)}
                style={{
                  alignItems: "center",
                  backgroundColor: selected
                    ? colors.primarySoft
                    : colors.background,
                  borderRadius: 14,
                  flexDirection: "row",
                  gap: 12,
                  padding: 14,
                }}
              >
                <View
                  style={{
                    backgroundColor: calendar.color ?? colors.primary,
                    borderRadius: 999,
                    height: 12,
                    width: 12,
                  }}
                />
                <Text
                  selectable
                  style={{
                    color: colors.heading,
                    flex: 1,
                    fontSize: 16,
                    fontWeight: selected ? "700" : "500",
                  }}
                >
                  {calendar.title}
                </Text>
              </Pressable>
            );
          })}
        </Card>
      ) : null}

      {flow.pendingFinalization ? (
        <Text selectable style={{ color: colors.warning, fontSize: 14 }}>
          The Android event exists. Retry will only finish saving it in Remna.
        </Text>
      ) : null}
      {error ? (
        <Text selectable style={{ color: colors.error, fontSize: 14 }}>
          {error}
        </Text>
      ) : null}
      <PrimaryButton loading={saving} onPress={() => void confirm()}>
        {flow.pendingFinalization
          ? "Retry saving in Remna"
          : calendars
            ? "Create calendar event"
            : "Continue to calendar"}
      </PrimaryButton>
      <PrimaryButton
        disabled={saving}
        onPress={() => void reject()}
        tone="danger"
      >
        Discard draft
      </PrimaryButton>
    </ScrollView>
  );
}
