import { Module } from '@nestjs/common';
import { AnalysisCoreModule } from '../analysis/analysis-core.module';
import { VocabularyDraftService } from './vocabulary-draft.service';
import { VocabularyItemController } from './vocabulary-item.controller';
import { VocabularyItemService } from './vocabulary-item.service';
import { VocabularySelectionService } from './vocabulary-selection.service';

@Module({
  imports: [AnalysisCoreModule],
  controllers: [VocabularyItemController],
  providers: [
    VocabularyDraftService,
    VocabularyItemService,
    VocabularySelectionService,
  ],
  exports: [
    VocabularyDraftService,
    VocabularyItemService,
    VocabularySelectionService,
  ],
})
export class VocabularyModule {}
