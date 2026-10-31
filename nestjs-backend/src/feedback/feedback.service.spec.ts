import { HttpStatus } from '@nestjs/common';
import type { PrismaService } from '../prisma/prisma.service';
import { FEEDBACK_LIMIT, FeedbackService } from './feedback.service';

const userId = '0b8c6f0e-2c1d-4b8e-9d5e-1f2a3b4c5d6e';
const now = new Date('2026-10-14T09:30:00.000Z');

describe(FeedbackService.name, () => {
  const feedback = { findMany: jest.fn(), create: jest.fn() };
  const service = new FeedbackService({
    feedback,
  } as unknown as PrismaService);

  beforeEach(() => {
    jest.resetAllMocks();
    feedback.findMany.mockResolvedValue([]);
  });

  it('stores the trimmed message with the two versions', async () => {
    await service.send(
      userId,
      {
        message: '  The date was wrong. ',
        appVersion: '1.0 (1)',
        osVersion: 'Android 16',
      },
      now,
    );

    expect(feedback.create).toHaveBeenCalledWith({
      data: {
        userId,
        message: 'The date was wrong.',
        category: 'OTHER',
        appVersion: '1.0 (1)',
        osVersion: 'Android 16',
      },
    });
  });

  it.each([
    ['bug', 'BUG'],
    ['enhancement', 'ENHANCEMENT'],
    ['other', 'OTHER'],
  ])('stores category %s with the message', async (category, stored) => {
    await service.send(userId, { message: 'Hello', category }, now);

    expect(feedback.create).toHaveBeenCalledWith({
      data: {
        userId,
        message: 'Hello',
        category: stored,
        appVersion: null,
        osVersion: null,
      },
    });
  });

  it.each(['unknown', '', 'BUG', null, 5, ['bug']])(
    'rejects invalid category %j before accessing the database',
    async (category) => {
      await expect(
        service.send(userId, { message: 'Hello', category }, now),
      ).rejects.toMatchObject({
        status: HttpStatus.BAD_REQUEST,
        response: {
          code: 'INVALID_FEEDBACK',
          fieldErrors: { category: 'Choose a feedback type.' },
        },
      });
      expect(feedback.findMany).not.toHaveBeenCalled();
      expect(feedback.create).not.toHaveBeenCalled();
    },
  );

  it('counts only the messages of this user in the last 24 hours', async () => {
    await service.send(userId, { message: 'Hello' }, now);

    expect(feedback.findMany).toHaveBeenCalledWith(
      expect.objectContaining({
        where: {
          userId,
          createdAt: { gt: new Date('2026-10-13T09:30:00.000Z') },
        },
      }),
    );
  });

  it.each([
    ['no body', undefined],
    ['an empty message', { message: '   ' }],
    ['a message that is too long', { message: 'a'.repeat(2_001) }],
    ['a message that is not text', { message: 5 }],
  ])('answers INVALID_FEEDBACK for %s', async (_name, body) => {
    await expect(service.send(userId, body, now)).rejects.toMatchObject({
      status: HttpStatus.BAD_REQUEST,
      response: {
        code: 'INVALID_FEEDBACK',
        fieldErrors: { message: expect.any(String) as string },
      },
    });
    expect(feedback.create).not.toHaveBeenCalled();
  });

  it('answers RATE_LIMITED for one message more than the limit, with the wait', async () => {
    // The oldest of the 5 messages is 23 hours old, so one hour is left.
    feedback.findMany.mockResolvedValue(
      Array.from({ length: FEEDBACK_LIMIT }, (_, index) => ({
        createdAt: new Date(now.getTime() - (23 - index) * 60 * 60 * 1_000),
      })),
    );

    await expect(
      service.send(userId, { message: 'Hello' }, now),
    ).rejects.toMatchObject({
      status: HttpStatus.TOO_MANY_REQUESTS,
      code: 'RATE_LIMITED',
      details: { retryAfterSeconds: 3_600 },
    });
    expect(feedback.create).not.toHaveBeenCalled();
  });
});
