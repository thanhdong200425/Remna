import { Module } from '@nestjs/common';
import { ContactDraftService } from './contact-draft.service';
import { ContactHandler } from './contact.handler';

@Module({
  providers: [ContactDraftService, ContactHandler],
  exports: [ContactDraftService, ContactHandler],
})
export class ContactModule {}
