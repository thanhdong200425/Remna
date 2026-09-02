import { Text, TextInput, View } from "react-native";

import { colors, spacing } from "@/constants/theme";

export function FormField({
  label,
  value,
  onChangeText,
  placeholder,
  error,
  needsReview = false,
  multiline = false,
  keyboardType = "default",
}: {
  label: string;
  value: string;
  onChangeText: (value: string) => void;
  placeholder?: string;
  error?: string;
  needsReview?: boolean;
  multiline?: boolean;
  keyboardType?: "default" | "number-pad";
}) {
  const borderColor = error
    ? colors.error
    : needsReview
      ? colors.warning
      : colors.outline;

  return (
    <View style={{ gap: spacing.small }}>
      <Text
        selectable
        style={{ color: colors.heading, fontSize: 14, fontWeight: "700" }}
      >
        {label}
      </Text>
      <TextInput
        accessibilityLabel={label}
        keyboardType={keyboardType}
        multiline={multiline}
        onChangeText={onChangeText}
        placeholder={placeholder}
        placeholderTextColor={colors.muted}
        value={value}
        style={{
          backgroundColor: colors.background,
          borderColor,
          borderCurve: "continuous",
          borderRadius: 14,
          borderWidth: 1,
          color: colors.heading,
          fontSize: 16,
          minHeight: multiline ? 104 : 50,
          paddingHorizontal: 14,
          paddingVertical: 12,
          textAlignVertical: multiline ? "top" : "center",
        }}
      />
      {error ? (
        <Text selectable style={{ color: colors.error, fontSize: 13 }}>
          {error}
        </Text>
      ) : needsReview ? (
        <Text selectable style={{ color: colors.warning, fontSize: 13 }}>
          Check this field.
        </Text>
      ) : null}
    </View>
  );
}
