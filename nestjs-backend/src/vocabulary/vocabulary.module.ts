import { Module } from '@nestjs/common';
import { AnalysisCoreModule } from '../analysis/analysis-core.module';
import { VocabularyDraftService } from './vocabulary-draft.service';
import { VocabularyHandler } from './vocabulary.handler';
import { VocabularySelectionService } from './vocabulary-selection.service';

@Module({
  imports: [AnalysisCoreModule],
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
