import { HttpStatus, Injectable, Logger } from '@nestjs/common';
import { AuthApiException } from '../auth/auth-api.exception';
import { PrismaService } from '../prisma/prisma.service';
import { feedbackSchema } from './feedback.schemas';
import { FeedbackCategory } from '../generated/prisma/enums';

const feedbackCategories = {
  bug: FeedbackCategory.BUG,
  enhancement: FeedbackCategory.ENHANCEMENT,
  other: FeedbackCategory.OTHER,
};

/** Messages one user can send in `FEEDBACK_WINDOW_MS`. */
export const FEEDBACK_LIMIT = 5;
const FEEDBACK_WINDOW_MS = 24 * 60 * 60 * 1_000;

/** Stores the messages of the Help & feedback form. Nothing reads them yet. */
@Injectable()
export class FeedbackService {
  private readonly logger = new Logger(FeedbackService.name);

  constructor(private readonly prisma: PrismaService) {}

  async send(userId: string, input: unknown, now = new Date()): Promise<void> {
    const body = feedbackSchema.safeParse(input ?? {});
    if (!body.success) {
      const issue = body.error.issues[0];
      throw new AuthApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_FEEDBACK',
        'The message is not valid.',
        {
          fieldErrors: { [String(issue.path[0] ?? 'message')]: issue.message },
        },
      );
    }

    const windowStart = new Date(now.getTime() - FEEDBACK_WINDOW_MS);
    const recent = await this.prisma.feedback.findMany({
      where: { userId, createdAt: { gt: windowStart } },
      orderBy: { createdAt: 'asc' },
      select: { createdAt: true },
    });
    if (recent.length >= FEEDBACK_LIMIT) {
      // The oldest message of the window leaves it first.
      const free = recent[recent.length - FEEDBACK_LIMIT].createdAt;
      const retryAfterSeconds = Math.max(
        1,
        Math.ceil(
          (free.getTime() + FEEDBACK_WINDOW_MS - now.getTime()) / 1_000,
        ),
      );
      throw new AuthApiException(
        HttpStatus.TOO_MANY_REQUESTS,
        'RATE_LIMITED',
        'Too many messages. Try again later.',
        { retryAfterSeconds },
      );
    }

    await this.prisma.feedback.create({
      data: {
        userId,
        message: body.data.message,
        category: feedbackCategories[body.data.category],
        appVersion: body.data.appVersion ?? null,
        osVersion: body.data.osVersion ?? null,
      },
    });
    // The user id only. The message is private text of the user.
    this.logger.log(`feedback stored for user ${userId}`);
  }
}
