import { router, type Href } from "expo-router";
import { RefreshControl, ScrollView, Text, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";

import { useAnalysisFlow } from "@/components/analysis-flow-provider";
import {
  FloatingNavBar,
  NAV_BAR_CLEARANCE,
} from "@/components/floating-nav-bar";
import { Button } from "@/components/ui/button";
import { Icon } from "@/components/ui/icon";
import { IconButton } from "@/components/ui/icon-button";
import { ListRow } from "@/components/ui/list-row";
import { colors, radii, spacing } from "@/constants/theme";
import { useSavedItems } from "@/hooks/use-saved-items";
import { useScreenshotPicker } from "@/hooks/use-screenshot-picker";
import {
  savedItemHref,
  savedItemSubtitle,
  savedItemTitle,
} from "@/lib/saved-item-display";

export function HomeScreen() {
  const flow = useAnalysisFlow();
  const insets = useSafeAreaInsets();
  const { items, loading, error, reload } = useSavedItems();
  const picker = useScreenshotPicker();

  // A vocabulary draft has no card until a word is chosen.
  const resumeHref = (
    !flow.analysis
      ? "/preview"
      : flow.analysis.kind === "calendar" || flow.vocabularySelection
        ? "/draft"
        : "/choose-word"
  ) as Href;

  const problem = picker.error ?? error;

  return (
    <View style={{ backgroundColor: colors.background, flex: 1 }}>
      <ScrollView
        contentInsetAdjustmentBehavior="automatic"
        refreshControl={
          <RefreshControl
            refreshing={loading}
            onRefresh={() => void reload()}
          />
        }
        contentContainerStyle={{
          gap: spacing.medium,
          paddingBottom: NAV_BAR_CLEARANCE,
          paddingHorizontal: 20,
          paddingTop: insets.top + 4,
        }}
      >
        <View
          style={{
            alignItems: "center",
            flexDirection: "row",
            height: 52,
            justifyContent: "space-between",
          }}
        >
          <Text
            selectable
            style={{
              color: colors.heading,
              fontSize: 28,
              fontWeight: "700",
              letterSpacing: -0.4,
            }}
          >
            Remna
          </Text>
          <IconButton
            icon="search"
            label="Search saved items"
            onPress={() => router.replace("/library?focus=search" as Href)}
          />
        </View>

        <View
          style={{
            backgroundColor: colors.primarySoft,
            borderCurve: "continuous",
            borderRadius: radii.hero,
            gap: 14,
            padding: 22,
          }}
        >
          <Text
            selectable
            style={{
              color: colors.primary,
              fontSize: 12,
              fontWeight: "800",
              letterSpacing: 1.2,
            }}
          >
            SCREENSHOTS
          </Text>
          <Text
            selectable
            style={{
              color: colors.onPrimarySoft,
              fontSize: 26,
              fontWeight: "700",
              letterSpacing: -0.4,
              lineHeight: 31,
            }}
          >
            Turn a screenshot into an event or a word.
          </Text>
          <Text
            selectable
            style={{ color: "#4C5170", fontSize: 14, lineHeight: 20 }}
          >
            You review every field before anything is saved.
          </Text>
          <View style={{ gap: 10, marginTop: 2 }}>
            <Button
              label="Choose screenshot"
              onPress={() => void picker.choose()}
            />
            {flow.pendingScreenshot ? (
              <Button
                height={46}
                label="Resume draft"
                onPress={() => router.push(resumeHref)}
                variant="outlined"
              />
            ) : null}
          </View>
        </View>

        {problem ? (
          <Text selectable style={{ color: colors.error, fontSize: 14 }}>
            {problem}
          </Text>
        ) : null}

        <View style={{ gap: 12, marginTop: spacing.small }}>
          <View
            style={{
              alignItems: "center",
              flexDirection: "row",
              justifyContent: "space-between",
            }}
          >
            <Text
              selectable
              style={{ color: colors.heading, fontSize: 15, fontWeight: "700" }}
            >
              Recent
            </Text>
            <Text
              onPress={() => router.replace("/library" as Href)}
              style={{
                color: colors.primary,
                fontSize: 14,
                fontWeight: "600",
                paddingVertical: 13,
              }}
            >
              See all
            </Text>
          </View>

          {!loading && items.length === 0 ? (
            <View
              style={{
                alignItems: "center",
                backgroundColor: colors.card,
                borderCurve: "continuous",
                borderRadius: radii.card,
                flexDirection: "row",
                gap: 12,
                padding: 18,
              }}
            >
              <Icon color={colors.iconMuted} name="sparkle" size={22} />
              <Text
                selectable
                style={{ color: colors.muted, flex: 1, fontSize: 15 }}
              >
                Your confirmed events and words will appear here.
              </Text>
            </View>
          ) : null}

          {items.slice(0, 3).map((saved) => (
            <ListRow
              key={`${saved.kind}-${saved.item.id}`}
              kind={saved.kind}
              onPress={() => router.push(savedItemHref(saved))}
              subtitle={savedItemSubtitle(saved)}
              title={savedItemTitle(saved)}
            />
          ))}
        </View>
      </ScrollView>

      <FloatingNavBar active="home" onScan={() => void picker.choose()} />
    </View>
  );
}
