import type { INestApplication } from '@nestjs/common';
import { DocumentBuilder, SwaggerModule } from '@nestjs/swagger';

export function isSwaggerEnabled(nodeEnvironment: string): boolean {
  return nodeEnvironment !== 'production';
}

export function configureApplication(
  app: INestApplication,
  nodeEnvironment: string,
): void {
  app.setGlobalPrefix('api');
  app.enableShutdownHooks();

  if (!isSwaggerEnabled(nodeEnvironment)) {
    return;
  }

  const swaggerConfig = new DocumentBuilder()
    .setTitle('Remnas NestJS API')
    .setDescription('Independent NestJS API for Remnas')
    .setVersion('0.1.0')
    .addBearerAuth()
    .build();
  const document = SwaggerModule.createDocument(app, swaggerConfig);

  SwaggerModule.setup('api/docs', app, document);
}
