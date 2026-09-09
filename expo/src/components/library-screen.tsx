import { useMemo, useRef, useState } from "react";
import {
  RefreshControl,
  ScrollView,
  Text,
  TextInput,
  View,
} from "react-native";
import { router, useLocalSearchParams } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";

import {
  FloatingNavBar,
  NAV_BAR_CLEARANCE,
} from "@/components/floating-nav-bar";
import { Chip } from "@/components/ui/chip";
import { EmptyState } from "@/components/ui/empty-state";
import { Icon } from "@/components/ui/icon";
import { ListRow } from "@/components/ui/list-row";
import { SectionLabel } from "@/components/ui/section-label";
import { colors, spacing } from "@/constants/theme";
import { useSavedItems } from "@/hooks/use-saved-items";
import { useScreenshotPicker } from "@/hooks/use-screenshot-picker";
import {
  filterSavedItems,
  groupSavedItems,
  type LibraryFilter,
} from "@/lib/library-grouping";
import {
  savedItemHref,
  savedItemSubtitle,
  savedItemTitle,
} from "@/lib/saved-item-display";

const FILTERS: { id: LibraryFilter; label: string }[] = [
  { id: "all", label: "All" },
  { id: "calendar", label: "Events" },
  { id: "vocabulary", label: "Words" },
];

export function LibraryScreen() {
  const insets = useSafeAreaInsets();
  const { focus } = useLocalSearchParams<{ focus?: string }>();
  const { items, loading, error, reload } = useSavedItems();
  const picker = useScreenshotPicker();
  const search = useRef<TextInput>(null);
  const [filter, setFilter] = useState<LibraryFilter>("all");
  const [query, setQuery] = useState("");

  const groups = useMemo(
    () => groupSavedItems(filterSavedItems(items, filter, query)),
    [items, filter, query],
  );

  const nothingSaved = !loading && items.length === 0;
  const nothingMatched = !loading && items.length > 0 && groups.length === 0;
  const problem = picker.error ?? error;

  return (
    <View style={{ backgroundColor: colors.background, flex: 1 }}>
      <ScrollView
        contentInsetAdjustmentBehavior="automatic"
        keyboardShouldPersistTaps="handled"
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
        <Text
          selectable
          style={{
            color: colors.heading,
            fontSize: 28,
            fontWeight: "700",
            height: 52,
            letterSpacing: -0.4,
            lineHeight: 52,
          }}
        >
          Library
        </Text>

        <View
          style={{
            alignItems: "center",
            backgroundColor: colors.surfaceTonal,
            borderCurve: "continuous",
            borderRadius: 999,
            flexDirection: "row",
            gap: 10,
            height: 48,
            paddingHorizontal: 18,
          }}
        >
          <Icon color={colors.muted} name="search" size={20} />
          <TextInput
            accessibilityLabel="Search saved items"
            autoFocus={focus === "search"}
            onChangeText={setQuery}
            placeholder="Search saved items"
            placeholderTextColor={colors.muted}
            ref={search}
            returnKeyType="search"
            style={{ color: colors.heading, flex: 1, fontSize: 15 }}
            value={query}
          />
        </View>

        <View style={{ flexDirection: "row", gap: spacing.small }}>
          {FILTERS.map((entry) => (
            <Chip
              key={entry.id}
              label={entry.label}
              onPress={() => setFilter(entry.id)}
              selected={filter === entry.id}
            />
          ))}
        </View>

        {problem ? (
          <Text selectable style={{ color: colors.error, fontSize: 14 }}>
            {problem}
          </Text>
        ) : null}

        {nothingSaved ? (
          <View style={{ paddingTop: 48 }}>
            <EmptyState
              art="library"
              body="Share a screenshot to Remna, or choose one here. Confirmed events and words land in this list."
              title="Nothing saved yet"
            />
          </View>
        ) : null}

        {nothingMatched ? (
          <Text
            selectable
            style={{
              color: colors.muted,
              fontSize: 15,
              paddingTop: 32,
              textAlign: "center",
            }}
          >
            {query.trim()
              ? "Nothing here matches that search."
              : filter === "calendar"
                ? "No events saved yet."
                : "No words saved yet."}
          </Text>
        ) : null}

        {groups.map((group) => (
          <View key={group.label} style={{ gap: 10 }}>
            <SectionLabel>{group.label}</SectionLabel>
            {group.items.map((saved) => (
              <ListRow
                key={`${saved.kind}-${saved.item.id}`}
                kind={saved.kind}
                onPress={() => router.push(savedItemHref(saved))}
                subtitle={savedItemSubtitle(saved)}
                title={savedItemTitle(saved)}
              />
            ))}
          </View>
        ))}
      </ScrollView>

      <FloatingNavBar active="library" onScan={() => void picker.choose()} />
    </View>
  );
}
