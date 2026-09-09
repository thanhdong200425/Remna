import { ApiProperty } from '@nestjs/swagger';

export class AnalyzeScreenshotDto {
  @ApiProperty({
    type: 'string',
    format: 'binary',
    description: 'Screenshot image to analyze.',
  })
  screenshot: any;

  @ApiProperty({
    type: 'string',
    description:
      'JSON object with now (ISO-8601 offset datetime), IANA timeZone, and locale.',
    example:
      '{"now":"2026-09-02T14:00:00.000+07:00","timeZone":"Asia/Ho_Chi_Minh","locale":"en-US"}',
  })
  context: string;
}
