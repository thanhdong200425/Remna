import { Injectable } from '@nestjs/common';
import { Prisma, type Session, type User } from '../generated/prisma/client';
import { PrismaService } from '../prisma/prisma.service';

export type UserRecord = User;
export type SessionRecord = Session;

export type NewSession = {
  userId: string;
  familyId: string;
  deviceId: string;
  refreshTokenHash: string;
  expiresAt: Date;
};

export class UniqueConstraintError extends Error {}

@Injectable()
export class AuthRepository {
  constructor(private readonly prisma: PrismaService) {}

  findUserByEmail(email: string): Promise<UserRecord | null> {
    return this.prisma.user.findUnique({ where: { email } });
  }

  findUserByGoogleSub(googleSub: string): Promise<UserRecord | null> {
    return this.prisma.user.findUnique({ where: { googleSub } });
  }

  findUserById(id: string): Promise<UserRecord | null> {
    return this.prisma.user.findUnique({ where: { id } });
  }

  /** Throws UniqueConstraintError when the email is already used. */
  createPasswordUser(email: string, passwordHash: string): Promise<UserRecord> {
    return this.unique(() =>
      this.prisma.user.create({
        data: { email, passwordHash, emailVerifiedAt: new Date() },
      }),
    );
  }

  /** Throws UniqueConstraintError when the email or Google account is already used. */
  createGoogleUser(email: string, googleSub: string): Promise<UserRecord> {
    return this.unique(() =>
      this.prisma.user.create({
        data: { email, googleSub, emailVerifiedAt: new Date() },
      }),
    );
  }

  linkGoogle(userId: string, googleSub: string): Promise<UserRecord> {
    return this.unique(() =>
      this.prisma.user.update({ where: { id: userId }, data: { googleSub } }),
    );
  }

  /** Saves the new hash and revokes every session of the user, together. */
  async setPasswordAndRevokeSessions(
    userId: string,
    passwordHash: string,
  ): Promise<UserRecord> {
    const [user] = await this.prisma.$transaction([
      this.prisma.user.update({
        where: { id: userId },
        data: { passwordHash },
      }),
      this.prisma.session.updateMany({
        where: { userId, revokedAt: null },
        data: { revokedAt: new Date() },
      }),
    ]);
    return user;
  }

  async createSession(session: NewSession): Promise<void> {
    await this.prisma.session.create({ data: session });
  }

  findSessionByHash(refreshTokenHash: string): Promise<SessionRecord | null> {
    return this.prisma.session.findUnique({ where: { refreshTokenHash } });
  }

  async revokeFamily(familyId: string): Promise<void> {
    await this.prisma.session.updateMany({
      where: { familyId, revokedAt: null },
      data: { revokedAt: new Date() },
    });
  }

  /**
   * Revokes `current` and adds its replacement in one transaction. The update
   * only matches while `revokedAt` is empty, so when two requests race with
   * the same token only one wins. Returns the user, or null for the loser.
   */
  rotateSession(
    current: SessionRecord,
    next: { refreshTokenHash: string; expiresAt: Date },
  ): Promise<UserRecord | null> {
    return this.prisma.$transaction(async (tx) => {
      const { count } = await tx.session.updateMany({
        where: { id: current.id, revokedAt: null },
        data: { revokedAt: new Date() },
      });
      if (count !== 1) return null;

      await tx.session.create({
        data: {
          userId: current.userId,
          familyId: current.familyId,
          deviceId: current.deviceId,
          ...next,
        },
      });
      return tx.user.findUnique({ where: { id: current.userId } });
    });
  }

  /** Returns null when the user is gone. */
  async updateDisplayName(
    id: string,
    displayName: string | null,
  ): Promise<UserRecord | null> {
    const { count } = await this.prisma.user.updateMany({
      where: { id },
      data: { displayName },
    });
    return count === 1 ? this.prisma.user.findUnique({ where: { id } }) : null;
  }

  /** Sessions go with the user by cascade. */
  async deleteUser(id: string): Promise<void> {
    await this.prisma.user.deleteMany({ where: { id } });
  }

  async deleteExpiredSessions(now: Date): Promise<number> {
    const { count } = await this.prisma.session.deleteMany({
      where: { expiresAt: { lt: now } },
    });
    return count;
  }

  private async unique<T>(write: () => Promise<T>): Promise<T> {
    try {
      return await write();
    } catch (error) {
      if (
        error instanceof Prisma.PrismaClientKnownRequestError &&
        error.code === 'P2002'
      ) {
        throw new UniqueConstraintError();
      }
      throw error;
    }
  }
}
