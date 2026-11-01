import { Module } from '@nestjs/common';
import { AnalysisCoreModule } from '../analysis/analysis-core.module';
import { UsageModule } from '../usage/usage.module';
import { VocabularyDraftService } from './vocabulary-draft.service';
import { VocabularyHandler } from './vocabulary.handler';
import { VocabularySelectionService } from './vocabulary-selection.service';

@Module({
  imports: [AnalysisCoreModule, UsageModule],
  providers: [
    VocabularyDraftService,
    VocabularyHandler,
    VocabularySelectionService,
  ],
  exports: [
    VocabularyDraftService,
    VocabularyHandler,
    VocabularySelectionService,
  ],
})
export class VocabularyModule {}
