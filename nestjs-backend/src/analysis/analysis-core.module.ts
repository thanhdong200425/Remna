import { Module } from '@nestjs/common';
import { LangChainAnalysisAgent } from './analysis-agent.service';
import { AnalysisRepository } from './analysis.repository';
import { ImageStorageService } from './image-storage.service';
import { ImageValidatorService } from './image-validator.service';
import { LocalProductApiGuard } from './local-product-api.guard';
import { ScreenshotAccessService } from './screenshot-access.service';

const shared = [
  AnalysisRepository,
  ImageStorageService,
  ImageValidatorService,
  LangChainAnalysisAgent,
  LocalProductApiGuard,
  ScreenshotAccessService,
];

/**
 * Intake plumbing shared by every action. Feature modules import this; the
 * AnalysisModule imports this plus the feature modules, so nothing cycles.
 */
@Module({
  providers: shared,
  exports: shared,
})
export class AnalysisCoreModule {}
