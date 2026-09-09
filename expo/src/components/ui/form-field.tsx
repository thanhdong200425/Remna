import { Text, TextInput, View } from "react-native";

import { colors, radii, spacing } from "@/constants/theme";
import { SectionLabel } from "@/components/ui/section-label";

export function fieldTone(error?: string, needsReview?: boolean) {
  if (error) {
    return {
      borderColor: colors.error,
      borderWidth: 2,
      backgroundColor: "#FEF4F3",
    };
  }
  if (needsReview) {
    return {
      borderColor: colors.warningRing,
      borderWidth: 2,
      backgroundColor: colors.warningFill,
    };
  }
  return {
    borderColor: colors.outline,
    borderWidth: 1,
    backgroundColor: colors.fieldFill,
  };
}

export function FieldNote({
  error,
  needsReview,
}: {
  error?: string;
  needsReview?: boolean;
}) {
  if (error) {
    return (
      <Text selectable style={{ color: colors.error, fontSize: 12.5 }}>
        {error}
      </Text>
    );
  }
  if (needsReview) {
    return (
      <Text selectable style={{ color: colors.warning, fontSize: 12.5 }}>
        Low model confidence — confirm this.
      </Text>
    );
  }
  return null;
}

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
  return (
    <View style={{ gap: 5 }}>
      <SectionLabel>{label}</SectionLabel>
      <TextInput
        accessibilityLabel={label}
        keyboardType={keyboardType}
        multiline={multiline}
        onChangeText={onChangeText}
        placeholder={placeholder}
        placeholderTextColor={colors.iconMuted}
        value={value}
        style={{
          borderCurve: "continuous",
          borderRadius: radii.field,
          color: colors.heading,
          fontSize: 16,
          minHeight: multiline ? 76 : 48,
          paddingHorizontal: 14,
          paddingVertical: multiline ? 12 : 0,
          textAlignVertical: multiline ? "top" : "center",
          ...fieldTone(error, needsReview),
        }}
      />
      <FieldNote error={error} needsReview={needsReview} />
    </View>
  );
}

export const fieldGap = spacing.small + 3;
