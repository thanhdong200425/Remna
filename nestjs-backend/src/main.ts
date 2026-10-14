import { ConfigService } from '@nestjs/config';
import { NestFactory } from '@nestjs/core';
import { AppModule } from './app.module';
import { configureApplication } from './setup-application';

async function bootstrap() {
  const app = await NestFactory.create(AppModule);
  const config = app.get(ConfigService);

  configureApplication(
    app,
    config.getOrThrow<string>('NODE_ENV'),
    config.get<string>('TRUST_PROXY'),
  );

  await app.listen(config.getOrThrow<number>('PORT'));
}

void bootstrap();
