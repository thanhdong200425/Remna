import { useMemo, useState } from "react";
import { router, type Href } from "expo-router";
import { ScrollView, Text, View } from "react-native";

import { useAnalysisFlow } from "@/components/analysis-flow-provider";
import { ActionRow, Button, TextButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Chip } from "@/components/ui/chip";
import { FormField } from "@/components/ui/form-field";
import { ScreenHeader } from "@/components/ui/screen-header";
import { SectionLabel } from "@/components/ui/section-label";
import { colors, spacing } from "@/constants/theme";
import { validateVocabularyCard } from "@/lib/vocabulary-card-validation";
import type {
  VocabularyDraftAnalysis,
  VocabularySelection,
} from "@/types/analysis";
import type { VocabularyCard } from "@/types/vocabulary";

const PARTS_OF_SPEECH = ["noun", "verb", "adjective", "adverb"];

export function VocabularyDraftCard({
  analysis,
  selection,
}: {
  analysis: VocabularyDraftAnalysis;
  selection: VocabularySelection;
}) {
  const flow = useAnalysisFlow();
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const card = selection.card;
  const errors = useMemo(() => validateVocabularyCard(card), [card]);

  const update = <K extends keyof VocabularyCard>(
    field: K,
    value: VocabularyCard[K],
  ) => {
    flow.updateCard({ ...card, [field]: value });
  };

  const save = async () => {
    if (Object.values(errors).some(Boolean)) {
      setError("Complete the required vocabulary fields first.");
      return;
    }
    setSaving(true);
    setError(null);
    try {
      const item = await flow.confirmVocabulary();
      router.replace(`/vocabulary-item/${item.id}` as Href);
    } catch (caught) {
      setError(
        caught instanceof Error ? caught.message : "Could not save the word.",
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

  const parts =
    card.partOfSpeech && !PARTS_OF_SPEECH.includes(card.partOfSpeech)
      ? [...PARTS_OF_SPEECH, card.partOfSpeech]
      : PARTS_OF_SPEECH;

  return (
    <View style={{ backgroundColor: colors.background, flex: 1 }}>
      <ScreenHeader title="Review word" />

      <ScrollView
        keyboardShouldPersistTaps="handled"
        contentContainerStyle={{
          gap: 12,
          paddingBottom: spacing.medium,
          paddingHorizontal: 16,
          paddingTop: 2,
        }}
      >
        {analysis.draft.sourceSentence ? (
          <View
            style={{
              backgroundColor: colors.surfaceTonal,
              borderCurve: "continuous",
              borderRadius: 18,
              gap: 6,
              padding: 15,
            }}
          >
            <SectionLabel>From this sentence</SectionLabel>
            <Text
              selectable
              style={{
                color: colors.body,
                fontSize: 14.5,
                fontStyle: "italic",
                lineHeight: 21,
              }}
            >
              {analysis.draft.sourceSentence}
            </Text>
          </View>
        ) : null}

        <Card gap={14} padding={18}>
          <FormField
            error={errors.term}
            label="Term"
            onChangeText={(value) => update("term", value)}
            value={card.term}
          />
          <FormField
            error={errors.pronunciation}
            label="Pronunciation"
            onChangeText={(value) => update("pronunciation", value || null)}
            placeholder="Not detected"
            value={card.pronunciation ?? ""}
          />

          <View style={{ gap: 8 }}>
            <SectionLabel>Part of speech</SectionLabel>
            <View
              style={{
                flexDirection: "row",
                flexWrap: "wrap",
                gap: spacing.small,
              }}
            >
              {parts.map((part) => (
                <Chip
                  key={part}
                  label={part}
                  onPress={() =>
                    update(
                      "partOfSpeech",
                      card.partOfSpeech === part ? null : part,
                    )
                  }
                  selected={card.partOfSpeech === part}
                  tone="word"
                />
              ))}
            </View>
          </View>

          <FormField
            error={errors.definition}
            label="Definition"
            multiline
            onChangeText={(value) => update("definition", value)}
            value={card.definition}
          />
          <FormField
            error={errors.example}
            label="Example"
            multiline
            onChangeText={(value) => update("example", value || null)}
            value={card.example ?? ""}
          />
        </Card>

        {error ? (
          <Text selectable style={{ color: colors.error, fontSize: 14 }}>
            {error}
          </Text>
        ) : null}
      </ScrollView>

      <View style={{ gap: 4, padding: 16, paddingTop: 12 }}>
        <TextButton
          disabled={saving}
          label="Choose a different word"
          onPress={() => router.replace("/choose-word" as Href)}
        />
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
            label="Save word"
            loading={saving}
            onPress={() => void save()}
          />
        </ActionRow>
      </View>
    </View>
  );
}
