import { useEffect, useMemo, useState } from "react";
import { router, type Href } from "expo-router";
import { ScrollView, Text, TextInput, View } from "react-native";

import { useAnalysisFlow } from "@/components/analysis-flow-provider";
import { ActionRow, Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Chip } from "@/components/ui/chip";
import { ScreenHeader } from "@/components/ui/screen-header";
import { SectionLabel } from "@/components/ui/section-label";
import { colors, radii, spacing } from "@/constants/theme";
import { segmentSentence } from "@/lib/candidate-highlighting";
import type { VocabularyCandidate } from "@/types/vocabulary";

export function WordChoiceScreen() {
  const flow = useAnalysisFlow();
  const analysis = flow.analysis;
  const [term, setTerm] = useState("");
  const [looking, setLooking] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!analysis || analysis.kind !== "vocabulary") router.replace("/");
  }, [analysis]);

  const draft = analysis?.kind === "vocabulary" ? analysis.draft : null;
  const { segments } = useMemo(
    () =>
      segmentSentence(draft?.sourceSentence ?? null, draft?.candidates ?? []),
    [draft],
  );

  if (!draft) return null;

  const selectedTerm = flow.vocabularySelection?.selectedTerm ?? null;
  const selected =
    draft.candidates.find((candidate) => candidate.term === selectedTerm) ??
    null;

  const choose = (candidate: VocabularyCandidate) => {
    flow.selectCandidate(candidate);
  };

  const lookUp = async () => {
    const value = term.trim();
    if (!value) {
      setError("Type the word you want to save.");
      return;
    }
    setLooking(true);
    setError(null);
    try {
      const found = await flow.submitTerm(value);
      setTerm("");
      if (!found) {
        setError("Remna could not select that word. Pick one above instead.");
        return;
      }
      router.push("/draft" as Href);
    } catch (caught) {
      setError(
        caught instanceof Error
          ? caught.message
          : "Could not look up that word.",
      );
    } finally {
      setLooking(false);
    }
  };

  const discard = () => void flow.reject().then(() => router.replace("/"));

  return (
    <View style={{ backgroundColor: colors.background, flex: 1 }}>
      <ScreenHeader title="Choose your word" />

      <ScrollView
        keyboardShouldPersistTaps="handled"
        contentContainerStyle={{
          gap: 14,
          paddingHorizontal: 20,
          paddingTop: 2,
        }}
      >
        <Text
          selectable
          style={{ color: "#4C5170", fontSize: 14, lineHeight: 20 }}
        >
          Tap the word you meant. Remna found {draft.candidates.length}{" "}
          {draft.candidates.length === 1 ? "word" : "words"} in this sentence.
        </Text>

        {segments.length > 0 ? (
          <Card>
            <Text
              style={{ color: colors.heading, fontSize: 17, lineHeight: 38 }}
            >
              {segments.map((segment, index) =>
                segment.type === "text" ? (
                  <Text key={index}>{segment.value}</Text>
                ) : (
                  <Text
                    accessibilityRole="button"
                    key={index}
                    onPress={() => choose(segment.candidate)}
                    style={{
                      backgroundColor:
                        segment.candidate.term === selectedTerm
                          ? colors.successSoft
                          : colors.warningSoft,
                      color:
                        segment.candidate.term === selectedTerm
                          ? colors.success
                          : "#6B4E00",
                      fontWeight: "700",
                    }}
                  >
                    {" "}
                    {segment.value}{" "}
                  </Text>
                ),
              )}
            </Text>
          </Card>
        ) : null}

        <View
          style={{ flexDirection: "row", flexWrap: "wrap", gap: spacing.small }}
        >
          {draft.candidates.map((candidate) => (
            <Chip
              key={`${candidate.origin}-${candidate.term}`}
              label={candidate.term}
              onPress={() => choose(candidate)}
              selected={candidate.term === selectedTerm}
              tone="word"
            />
          ))}
        </View>

        {selected ? (
          <Card gap={10}>
            <View
              style={{ alignItems: "center", flexDirection: "row", gap: 10 }}
            >
              <View
                style={{
                  backgroundColor: colors.successSoft,
                  borderCurve: "continuous",
                  borderRadius: 999,
                  paddingHorizontal: 10,
                  paddingVertical: 5,
                }}
              >
                <Text
                  style={{
                    color: colors.success,
                    fontSize: 11,
                    fontWeight: "700",
                    letterSpacing: 0.6,
                  }}
                >
                  SELECTED
                </Text>
              </View>
              {selected.partOfSpeech ? (
                <Text style={{ color: colors.muted, fontSize: 13 }}>
                  {selected.partOfSpeech}
                </Text>
              ) : null}
            </View>
            <Text
              selectable
              style={{
                color: colors.heading,
                fontSize: 28,
                fontWeight: "700",
                letterSpacing: -0.5,
              }}
            >
              {selected.term}
            </Text>
            <Text
              selectable
              style={{ color: colors.body, fontSize: 15, lineHeight: 22 }}
            >
              {selected.definition}
            </Text>
          </Card>
        ) : null}

        <View style={{ gap: 10 }}>
          <SectionLabel>Don&rsquo;t see your word?</SectionLabel>
          <View style={{ flexDirection: "row", gap: spacing.small }}>
            <TextInput
              accessibilityLabel="Type another word"
              autoCapitalize="none"
              onChangeText={setTerm}
              onSubmitEditing={() => void lookUp()}
              placeholder="Type another word"
              placeholderTextColor={colors.iconMuted}
              value={term}
              style={{
                backgroundColor: colors.card,
                borderColor: colors.outline,
                borderCurve: "continuous",
                borderRadius: radii.field,
                borderWidth: 1,
                color: colors.heading,
                flex: 1,
                fontSize: 15,
                height: 52,
                paddingHorizontal: 14,
              }}
            />
            <Button
              height={52}
              label="Look up"
              loading={looking}
              onPress={() => void lookUp()}
              variant="tonal"
            />
          </View>
        </View>

        {error ? (
          <Text selectable style={{ color: colors.error, fontSize: 14 }}>
            {error}
          </Text>
        ) : null}
      </ScrollView>

      <View style={{ padding: 20, paddingTop: 12 }}>
        <ActionRow>
          <Button
            disabled={looking}
            flex={1}
            label="Discard"
            onPress={discard}
            variant="danger"
          />
          <Button
            disabled={!selected || looking}
            flex={1.8}
            label="Continue"
            onPress={() => router.push("/draft" as Href)}
          />
        </ActionRow>
      </View>
    </View>
  );
}
