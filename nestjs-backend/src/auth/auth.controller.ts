import {
  Body,
  Controller,
  Headers,
  HttpCode,
  HttpStatus,
  Ip,
  Post,
  UseFilters,
} from '@nestjs/common';
import { ApiBody, ApiHeader, ApiTags } from '@nestjs/swagger';
import { AuthExceptionFilter } from './auth-api.exception';
import {
  type CodeSentResult,
  type EmailCheckResult,
  AuthService,
} from './auth.service';
import {
  codeRequestSchema,
  DEVICE_ID_HEADER,
  emailCheckSchema,
  emailCodeSchema,
  googleSignInSchema,
  logInSchema,
  parseAuthRequest,
  passwordResetSchema,
  refreshSchema,
  type SessionResponse,
  signUpSchema,
} from './auth.schemas';

const email = { type: 'string', example: 'an@example.com' };
const password = { type: 'string', example: 'correct horse battery' };
const code = { type: 'string', example: '123456' };
const refreshToken = { type: 'string', example: '5dG8qQ0wX2...' };
const language = {
  type: 'string',
  enum: ['en', 'vi'],
  default: 'en',
  description: 'The language of the code email.',
};

/** `optional` holds the properties that a request can leave out. */
function body(
  properties: Record<string, object>,
  optional: Record<string, object> = {},
) {
  return {
    schema: {
      type: 'object',
      required: Object.keys(properties),
      properties: { ...properties, ...optional },
    },
  };
}

/** docs/auth-contract.md. Every route needs the device id header. */
@ApiTags('auth')
@ApiHeader({
  name: 'X-Remna-Device-Id',
  required: true,
  description: 'UUID the app creates on first launch. Used for rate limits.',
})
@Controller('auth')
@UseFilters(AuthExceptionFilter)
export class AuthController {
  constructor(private readonly auth: AuthService) {}

  @Post('email/check')
  @HttpCode(HttpStatus.OK)
  @ApiBody(body({ email }))
  checkEmail(
    @Body() raw: unknown,
    @Headers(DEVICE_ID_HEADER) deviceId: string | undefined,
    @Ip() ip: string,
  ): Promise<EmailCheckResult> {
    const input = parseAuthRequest(emailCheckSchema, raw, deviceId);
    return this.auth.checkEmail({ ...input, ip });
  }

  @Post('signup')
  @HttpCode(HttpStatus.ACCEPTED)
  @ApiBody(body({ email, password }, { language }))
  signUp(
    @Body() raw: unknown,
    @Headers(DEVICE_ID_HEADER) deviceId: string | undefined,
    @Ip() ip: string,
  ): Promise<CodeSentResult> {
    const input = parseAuthRequest(signUpSchema, raw, deviceId);
    return this.auth.signUp({ ...input, ip });
  }

  @Post('signup/verify')
  @HttpCode(HttpStatus.CREATED)
  @ApiBody(body({ email, code }))
  verifySignUp(
    @Body() raw: unknown,
    @Headers(DEVICE_ID_HEADER) deviceId: string | undefined,
    @Ip() ip: string,
  ): Promise<SessionResponse> {
    const input = parseAuthRequest(emailCodeSchema, raw, deviceId);
    return this.auth.verifySignUp({ ...input, ip });
  }

  @Post('login')
  @HttpCode(HttpStatus.OK)
  @ApiBody(body({ email, password }))
  logIn(
    @Body() raw: unknown,
    @Headers(DEVICE_ID_HEADER) deviceId: string | undefined,
    @Ip() ip: string,
  ): Promise<SessionResponse> {
    const input = parseAuthRequest(logInSchema, raw, deviceId);
    return this.auth.logIn({ ...input, ip });
  }

  @Post('code')
  @HttpCode(HttpStatus.ACCEPTED)
  @ApiBody(
    body(
      {
        email,
        purpose: { type: 'string', enum: ['login', 'password_reset'] },
      },
      { language },
    ),
  )
  requestCode(
    @Body() raw: unknown,
    @Headers(DEVICE_ID_HEADER) deviceId: string | undefined,
    @Ip() ip: string,
  ): Promise<CodeSentResult> {
    const input = parseAuthRequest(codeRequestSchema, raw, deviceId);
    return this.auth.requestCode({ ...input, ip });
  }

  @Post('code/login')
  @HttpCode(HttpStatus.OK)
  @ApiBody(body({ email, code }))
  logInWithCode(
    @Body() raw: unknown,
    @Headers(DEVICE_ID_HEADER) deviceId: string | undefined,
    @Ip() ip: string,
  ): Promise<SessionResponse> {
    const input = parseAuthRequest(emailCodeSchema, raw, deviceId);
    return this.auth.logInWithCode({ ...input, ip });
  }

  @Post('password/reset')
  @HttpCode(HttpStatus.OK)
  @ApiBody(body({ email, code, newPassword: password }))
  resetPassword(
    @Body() raw: unknown,
    @Headers(DEVICE_ID_HEADER) deviceId: string | undefined,
    @Ip() ip: string,
  ): Promise<SessionResponse> {
    const input = parseAuthRequest(passwordResetSchema, raw, deviceId);
    return this.auth.resetPassword({ ...input, ip });
  }

  @Post('google')
  @HttpCode(HttpStatus.OK)
  @ApiBody(body({ idToken: { type: 'string' } }))
  signInWithGoogle(
    @Body() raw: unknown,
    @Headers(DEVICE_ID_HEADER) deviceId: string | undefined,
    @Ip() ip: string,
  ): Promise<SessionResponse & { isNewUser: boolean }> {
    const input = parseAuthRequest(googleSignInSchema, raw, deviceId);
    return this.auth.signInWithGoogle({ ...input, ip });
  }

  @Post('refresh')
  @HttpCode(HttpStatus.OK)
  @ApiBody(body({ refreshToken }))
  refresh(
    @Body() raw: unknown,
    @Headers(DEVICE_ID_HEADER) deviceId: string | undefined,
    @Ip() ip: string,
  ): Promise<SessionResponse> {
    const input = parseAuthRequest(refreshSchema, raw, deviceId);
    return this.auth.refresh({ ...input, ip });
  }

  @Post('logout')
  @HttpCode(HttpStatus.NO_CONTENT)
  @ApiBody(body({ refreshToken }))
  async logOut(
    @Body() raw: unknown,
    @Headers(DEVICE_ID_HEADER) deviceId: string | undefined,
    @Ip() ip: string,
  ): Promise<void> {
    const input = parseAuthRequest(refreshSchema, raw, deviceId);
    await this.auth.logOut({ ...input, ip });
  }
}
