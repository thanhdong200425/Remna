import { Module } from '@nestjs/common';
import { NoteDraftService } from './note-draft.service';
import { NoteHandler } from './note.handler';

@Module({
  providers: [NoteDraftService, NoteHandler],
  exports: [NoteDraftService, NoteHandler],
})
export class NoteModule {}
