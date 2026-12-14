import { z } from 'zod';
import { t } from '@/shared/i18n';

const MAX = 254;

/** Ô email của mọi form, cùng luật với `Email` ở backend. */
export const emailField = z
  .string()
  .trim()
  .min(1, t.validation.required('email'))
  .max(MAX, t.validation.tooLong(MAX))
  .regex(/^[^@\s]+@[^@\s]+\.[^@\s]+$/, t.validation.email);
