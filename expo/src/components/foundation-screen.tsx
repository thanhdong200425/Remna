import { ScrollView, Text, View } from "react-native";

import { colors, spacing } from "@/constants/theme";

const foundations = [
  "Android-first Expo application",
  "Supabase backend boundary ready",
  "Strict TypeScript and local checks",
] as const;

export function FoundationScreen() {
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
      <View
        style={{
          gap: spacing.large,
          width: "100%",
          maxWidth: 560,
          alignSelf: "center",
        }}
      >
        <View style={{ gap: spacing.small }}>
          <Text
            selectable
            style={{ color: colors.primary, fontSize: 14, fontWeight: "700" }}
          >
            REMNA
          </Text>
          <Text
            selectable
            style={{ color: colors.heading, fontSize: 34, fontWeight: "700" }}
          >
            Turn screenshots into useful actions.
          </Text>
          <Text
            selectable
            style={{ color: colors.muted, fontSize: 17, lineHeight: 25 }}
          >
            The local-first foundation is ready for product development.
          </Text>
        </View>

        <View
          style={{
            backgroundColor: colors.card,
            borderCurve: "continuous",
            borderRadius: 24,
            boxShadow: "0 8px 24px rgba(32, 26, 50, 0.08)",
            gap: spacing.medium,
            padding: spacing.large,
          }}
        >
          {foundations.map((foundation) => (
            <View
              key={foundation}
              style={{ alignItems: "center", flexDirection: "row", gap: 12 }}
            >
              <View
                style={{
                  backgroundColor: colors.primarySoft,
                  borderRadius: 999,
                  height: 10,
                  width: 10,
                }}
              />
              <Text
                selectable
                style={{ color: colors.heading, flex: 1, fontSize: 16 }}
              >
                {foundation}
              </Text>
            </View>
          ))}
        </View>
      </View>
    </ScrollView>
  );
}
