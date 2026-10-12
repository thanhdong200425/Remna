import { Module } from '@nestjs/common';
import { PlaceDraftService } from './place-draft.service';
import { PlaceHandler } from './place.handler';

@Module({
  providers: [PlaceDraftService, PlaceHandler],
  exports: [PlaceDraftService, PlaceHandler],
})
export class PlaceModule {}
