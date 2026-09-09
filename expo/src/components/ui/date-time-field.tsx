import { useState } from "react";
import { Platform, Pressable, Text, TextInput, View } from "react-native";
import { DateTimePickerAndroid } from "@react-native-community/datetimepicker";

import { Icon } from "@/components/ui/icon";
import { FieldNote, fieldTone } from "@/components/ui/form-field";
import { SectionLabel } from "@/components/ui/section-label";
import { colors, radii } from "@/constants/theme";
import {
  formatDateLabel,
  formatTimeLabel,
  toClockTime,
  toIsoDate,
  toPickerDate,
} from "@/lib/calendar-datetime";

/**
 * A tap target that opens the platform picker on Android. Everywhere else it
 * stays a typed field, so the same screen still works in the web export.
 */
export function DateTimeField({
  label,
  mode,
  date,
  time,
  onChange,
  error,
  needsReview = false,
  flex,
}: {
  label: string;
  mode: "date" | "time";
  date: string | null;
  time: string | null;
  onChange: (value: string | null) => void;
  error?: string;
  needsReview?: boolean;
  flex?: number;
}) {
  const raw = mode === "date" ? date : time;
  const [text, setText] = useState(raw ?? "");
  const pretty =
    mode === "date" ? formatDateLabel(date) : formatTimeLabel(time);
  const tone = fieldTone(error, needsReview);

  const open = () => {
    DateTimePickerAndroid.open({
      value: toPickerDate(date, time),
      mode,
      is24Hour: true,
      onChange: (event, picked) => {
        if (event.type !== "set" || !picked) return;
        onChange(mode === "date" ? toIsoDate(picked) : toClockTime(picked));
      },
    });
  };

  return (
    <View
      style={{
        flexGrow: flex,
        flexBasis: flex === undefined ? undefined : 0,
        gap: 5,
      }}
    >
      <SectionLabel>{label}</SectionLabel>
      {Platform.OS === "android" ? (
        <Pressable
          accessibilityHint={`Opens the ${mode} picker`}
          accessibilityLabel={label}
          accessibilityRole="button"
          onPress={open}
          style={({ pressed }) => ({
            alignItems: "center",
            borderCurve: "continuous",
            borderRadius: radii.field,
            flexDirection: "row",
            gap: 9,
            height: 48,
            opacity: pressed ? 0.8 : 1,
            paddingHorizontal: 14,
            ...tone,
          })}
        >
          <Icon
            color={needsReview ? colors.warning : colors.muted}
            name={mode === "date" ? "calendar" : "clock"}
            size={18}
          />
          <Text
            numberOfLines={1}
            style={{
              color: pretty ? colors.heading : colors.iconMuted,
              fontSize: 15,
              fontWeight: needsReview ? "600" : "500",
            }}
          >
            {pretty ?? (mode === "date" ? "Pick a date" : "Pick a time")}
          </Text>
        </Pressable>
      ) : (
        <TextInput
          accessibilityLabel={label}
          onBlur={() => onChange(text.trim() || null)}
          onChangeText={setText}
          placeholder={mode === "date" ? "YYYY-MM-DD" : "HH:mm"}
          placeholderTextColor={colors.iconMuted}
          value={text}
          style={{
            borderCurve: "continuous",
            borderRadius: radii.field,
            color: colors.heading,
            fontSize: 15,
            height: 48,
            paddingHorizontal: 14,
            ...tone,
          }}
        />
      )}
      <FieldNote error={error} needsReview={needsReview} />
    </View>
  );
}
