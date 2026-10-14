import { Module } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { JwtModule } from '@nestjs/jwt';
import { AnalysisCoreModule } from '../analysis/analysis-core.module';
import { AccessTokenGuard } from './access-token.guard';
import { AuthCleanupService } from './auth-cleanup.service';
import { AuthCodeService } from './auth-code.service';
import { AuthHasher } from './auth-hasher';
import {
  AuthRateLimiter,
  RateLimiterFactory,
  RedisRateLimiterFactory,
} from './auth-rate-limiter.service';
import {
  ACCESS_TOKEN_AUDIENCE,
  ACCESS_TOKEN_ISSUER,
  ACCESS_TOKEN_TTL_SECONDS,
  AuthTokensService,
} from './auth-tokens.service';
import { AuthController } from './auth.controller';
import { AuthRepository } from './auth.repository';
import { AuthService } from './auth.service';
import { BreachedPasswordChecker } from './breached-password.checker';
import { ConsoleEmailSender, EmailSender } from './email-sender';
import { ResendEmailSender } from './resend-email-sender';
import { GoogleIdTokenVerifier } from './google-id-token.verifier';
import { MeController } from './me.controller';
import { PasswordService } from './password.service';

@Module({
  imports: [
    // Account deletion also deletes the user's screenshot files. This is one
    // direction only: AnalysisCoreModule imports nothing from here.
    AnalysisCoreModule,
    JwtModule.registerAsync({
      inject: [ConfigService],
      useFactory: (config: ConfigService) => ({
        secret: config.getOrThrow<string>('JWT_ACCESS_SECRET'),
        signOptions: {
          algorithm: 'HS256',
          expiresIn: ACCESS_TOKEN_TTL_SECONDS,
          issuer: ACCESS_TOKEN_ISSUER,
          audience: ACCESS_TOKEN_AUDIENCE,
        },
        verifyOptions: {
          algorithms: ['HS256'],
          issuer: ACCESS_TOKEN_ISSUER,
          audience: ACCESS_TOKEN_AUDIENCE,
        },
      }),
    }),
  ],
  controllers: [AuthController, MeController],
  providers: [
    AccessTokenGuard,
    AuthCleanupService,
    AuthCodeService,
    AuthHasher,
    AuthRateLimiter,
    AuthRepository,
    AuthService,
    AuthTokensService,
    BreachedPasswordChecker,
    GoogleIdTokenVerifier,
    PasswordService,
    {
      provide: EmailSender,
      inject: [ConfigService],
      useFactory: (config: ConfigService): EmailSender =>
        config.get<string>('EMAIL_TRANSPORT') === 'resend'
          ? new ResendEmailSender(config)
          : new ConsoleEmailSender(),
    },
    { provide: RateLimiterFactory, useClass: RedisRateLimiterFactory },
  ],
  // For the product routes: AnalysisModule and ItemsModule import this module.
  exports: [AccessTokenGuard, AuthTokensService],
})
export class AuthModule {}
