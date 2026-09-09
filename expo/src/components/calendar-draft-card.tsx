import { useMemo, useState } from "react";
import { router, type Href } from "expo-router";
import { Image, Pressable, ScrollView, Text, View } from "react-native";

import { useAnalysisFlow } from "@/components/analysis-flow-provider";
import { ActionRow, Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Chip } from "@/components/ui/chip";
import { DateTimeField } from "@/components/ui/date-time-field";
import { FormField } from "@/components/ui/form-field";
import { Icon } from "@/components/ui/icon";
import { ScreenHeader } from "@/components/ui/screen-header";
import { SectionLabel } from "@/components/ui/section-label";
import { colors, radii, spacing } from "@/constants/theme";
import {
  listWritableCalendars,
  type WritableCalendar,
} from "@/integrations/android-calendar";
import {
  addMinutes,
  durationMinutes,
  formatDuration,
  formatTimeLabel,
} from "@/lib/calendar-datetime";
import { validateCalendarDraft } from "@/lib/calendar-draft-validation";
import {
  readSelectedCalendar,
  writeSelectedCalendar,
} from "@/lib/flow-storage";
import type { CalendarDraftAnalysis } from "@/types/analysis";
import type {
  CalendarDraft,
  CalendarField,
  CalendarWarning,
  ReservationDraft,
} from "@/types/calendar";

const warningCopy: Record<CalendarWarning, string> = {
  multiple_events: "Several events were found. Remna picked the one below.",
  past_start: "This event starts in the past. Confirm the date and time.",
  all_day_needs_time:
    "The screenshot shows an all-day event. Add a start time to continue.",
  recurrence_reduced_to_single:
    "Only the first occurrence will be created; recurrence is not included yet.",
};

const REMINDER_PRESETS: { label: string; minutes: number | null }[] = [
  { label: "None", minutes: null },
  { label: "10 min", minutes: 10 },
  { label: "30 min", minutes: 30 },
  { label: "1 hr", minutes: 60 },
];

export function CalendarDraftCard({
  analysis,
}: {
  analysis: CalendarDraftAnalysis;
}) {
  const flow = useAnalysisFlow();
  const [draft, setDraft] = useState<CalendarDraft>(analysis.draft);
  const [calendars, setCalendars] = useState<WritableCalendar[] | null>(null);
  const [selectedCalendar, setSelectedCalendar] = useState<string | null>(
    readSelectedCalendar(),
  );
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [showMore, setShowMore] = useState(false);
  const [showScreenshot, setShowScreenshot] = useState(false);

  const errors = useMemo(() => validateCalendarDraft(draft), [draft]);

  const needsReview = (field: CalendarField) =>
    draft.needsReviewFields.includes(field);

  const update = <K extends keyof CalendarDraft>(
    field: K,
    value: CalendarDraft[K],
  ) => {
    const next = { ...draft, [field]: value };
    setDraft(next);
    flow.updateDraft({ ...analysis, draft: next });
  };

  /**
   * End date and time live behind the disclosure, so a start moved past them
   * would fail validation somewhere the user cannot see. Shifting the end by
   * the duration the draft already had keeps the pair consistent instead.
   */
  const updateStart = (
    field: "startDate" | "startTime",
    value: string | null,
  ) => {
    const held = durationMinutes(
      draft.startDate,
      draft.startTime,
      draft.endDate,
      draft.endTime,
    );
    const next: CalendarDraft = { ...draft, [field]: value };
    if (held !== null && held > 0 && next.startDate && next.startTime) {
      const shifted = addMinutes(next.startDate, next.startTime, held);
      if (shifted) {
        next.endDate = shifted.date;
        next.endTime = shifted.time;
      }
    }
    setDraft(next);
    flow.updateDraft({ ...analysis, draft: next });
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
      // Reveal the collapsed section when that is where the problem is.
      if (errors.endDate || errors.endTime || errors.timeZone || errors.notes) {
        setShowMore(true);
      }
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
      const item = await flow.confirmCalendar(calendarId, reservation);
      router.replace(`/calendar-item/${item.id}` as Href);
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

  const minutes = durationMinutes(
    draft.startDate,
    draft.startTime,
    draft.endDate,
    draft.endTime,
  );
  const endsAt = formatTimeLabel(draft.endTime);
  const duration = formatDuration(minutes);
  const summary = [endsAt ? `Ends ${endsAt}` : null, duration, draft.timeZone]
    .filter(Boolean)
    .join(" · ");

  const reminders = REMINDER_PRESETS.some(
    (preset) => preset.minutes === draft.reminderMinutesBeforeStart,
  )
    ? REMINDER_PRESETS
    : [
        ...REMINDER_PRESETS,
        {
          label: `${draft.reminderMinutesBeforeStart} min`,
          minutes: draft.reminderMinutesBeforeStart,
        },
      ];

  const primaryLabel = flow.pendingFinalization
    ? "Retry saving"
    : calendars
      ? "Create event"
      : "Continue";

  return (
    <View style={{ backgroundColor: colors.background, flex: 1 }}>
      <ScreenHeader
        action={{
          icon: "image",
          label: showScreenshot ? "Hide the screenshot" : "View the screenshot",
          onPress: () => setShowScreenshot((shown) => !shown),
        }}
        title="Review event"
      />

      <ScrollView
        keyboardShouldPersistTaps="handled"
        contentContainerStyle={{
          gap: 10,
          paddingBottom: spacing.medium,
          paddingHorizontal: 16,
          paddingTop: 2,
        }}
      >
        {showScreenshot && flow.pendingScreenshot ? (
          <Image
            accessibilityLabel="Screenshot this draft came from"
            resizeMode="contain"
            source={{ uri: flow.pendingScreenshot.uri }}
            style={{
              backgroundColor: colors.surfaceTonal,
              borderRadius: radii.card,
              height: 260,
              width: "100%",
            }}
          />
        ) : null}

        {draft.warnings.map((warning) => (
          <View
            key={warning}
            style={{
              alignItems: "center",
              backgroundColor: colors.warningSoft,
              borderCurve: "continuous",
              borderRadius: radii.field,
              flexDirection: "row",
              gap: 9,
              paddingHorizontal: 13,
              paddingVertical: 10,
            }}
          >
            <Icon color={colors.warning} name="alert" size={17} />
            <Text
              selectable
              style={{
                color: "#6B4E00",
                flex: 1,
                fontSize: 12.5,
                lineHeight: 17,
              }}
            >
              {warningCopy[warning]}
            </Text>
          </View>
        ))}

        <Card gap={11} padding={15}>
          <FormField
            error={errors.title}
            label="Title"
            needsReview={needsReview("title")}
            onChangeText={(value) => update("title", value)}
            value={draft.title ?? ""}
          />

          <View style={{ gap: 5 }}>
            <View style={{ flexDirection: "row", gap: spacing.small }}>
              <DateTimeField
                date={draft.startDate}
                error={errors.startDate}
                flex={1.4}
                label="Date"
                mode="date"
                needsReview={needsReview("startDate")}
                onChange={(value) => updateStart("startDate", value)}
                time={draft.startTime}
              />
              <DateTimeField
                date={draft.startDate}
                error={errors.startTime}
                flex={1}
                label="Starts"
                mode="time"
                needsReview={needsReview("startTime")}
                onChange={(value) => updateStart("startTime", value)}
                time={draft.startTime}
              />
            </View>
            {summary ? (
              <Text selectable style={{ color: colors.muted, fontSize: 13 }}>
                {summary}
              </Text>
            ) : null}
          </View>

          <FormField
            error={errors.location}
            label="Location"
            needsReview={needsReview("location")}
            onChangeText={(value) => update("location", value || null)}
            value={draft.location ?? ""}
          />

          <View style={{ gap: 7 }}>
            <SectionLabel>Reminder</SectionLabel>
            <View style={{ flexDirection: "row", gap: spacing.small }}>
              {reminders.map((preset) => (
                <Chip
                  grow
                  key={preset.label}
                  label={preset.label}
                  onPress={() =>
                    update("reminderMinutesBeforeStart", preset.minutes)
                  }
                  selected={draft.reminderMinutesBeforeStart === preset.minutes}
                />
              ))}
            </View>
          </View>

          <Pressable
            accessibilityRole="button"
            onPress={() => setShowMore((shown) => !shown)}
            style={{
              alignItems: "center",
              borderTopColor: colors.divider,
              borderTopWidth: 1,
              flexDirection: "row",
              height: 44,
              justifyContent: "space-between",
            }}
          >
            <Text
              style={{
                color: colors.primaryInk,
                fontSize: 13.5,
                fontWeight: "600",
              }}
            >
              {showMore ? "Hide extra fields" : "End time, timezone and notes"}
            </Text>
            <Icon
              color={colors.primaryInk}
              name={showMore ? "chevronUp" : "chevronDown"}
              size={20}
            />
          </Pressable>

          {showMore ? (
            <View style={{ gap: 11 }}>
              <View style={{ flexDirection: "row", gap: spacing.small }}>
                <DateTimeField
                  date={draft.endDate}
                  error={errors.endDate}
                  flex={1.4}
                  label="End date"
                  mode="date"
                  needsReview={needsReview("endDate")}
                  onChange={(value) => update("endDate", value)}
                  time={draft.endTime}
                />
                <DateTimeField
                  date={draft.endDate}
                  error={errors.endTime}
                  flex={1}
                  label="Ends"
                  mode="time"
                  needsReview={needsReview("endTime")}
                  onChange={(value) => update("endTime", value)}
                  time={draft.endTime}
                />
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
                error={errors.notes}
                label="Notes"
                multiline
                needsReview={needsReview("notes")}
                onChangeText={(value) => update("notes", value || null)}
                value={draft.notes ?? ""}
              />
            </View>
          ) : null}
        </Card>

        {calendars ? (
          <View style={{ gap: 7 }}>
            <SectionLabel>Add to calendar</SectionLabel>
            <View
              style={{
                flexDirection: "row",
                flexWrap: "wrap",
                gap: spacing.small,
              }}
            >
              {calendars.map((calendar) => (
                <Chip
                  key={calendar.id}
                  label={calendar.title}
                  onPress={() => setSelectedCalendar(calendar.id)}
                  selected={calendar.id === selectedCalendar}
                />
              ))}
            </View>
          </View>
        ) : null}

        {flow.pendingFinalization ? (
          <Text selectable style={{ color: colors.warning, fontSize: 13 }}>
            The Android event exists. Retry will only finish saving it in Remna.
          </Text>
        ) : null}
        {error ? (
          <Text selectable style={{ color: colors.error, fontSize: 14 }}>
            {error}
          </Text>
        ) : null}
      </ScrollView>

      <View style={{ padding: 16, paddingTop: 12 }}>
        <ActionRow>
          <Button
            disabled={saving}
            flex={1}
            label="Discard"
            onPress={() => void reject()}
            variant="danger"
          />
          <Button
            flex={1.8}
            label={primaryLabel}
            loading={saving}
            onPress={() => void confirm()}
          />
        </ActionRow>
      </View>
    </View>
  );
}
