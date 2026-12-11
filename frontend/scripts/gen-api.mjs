// Sinh src/shared/lib/api-schema.d.ts từ openapi.json (file do backend OpenApiExportIT ghi ra).
// Chạy: pnpm gen:api (tự chạy sau pnpm install).
import { readFile, writeFile } from 'node:fs/promises';
import openapiTS, { astToString } from 'openapi-typescript';
import ts from 'typescript';

const NULL = ts.factory.createLiteralTypeNode(ts.factory.createNull());

const spec = JSON.parse(await readFile(new URL('../openapi.json', import.meta.url), 'utf8'));

const ast = await openapiTS(spec, {
  // Record Java không khai báo `required`: coi mọi trường là bắt buộc,
  // trường có thể null thì backend đánh dấu @Schema(nullable = true).
  propertiesRequiredByDefault: true,
  transform(schema) {
    // springdoc ghi trường $ref nullable thành { $ref, type: "null" }; openapi-typescript bỏ mất null.
    if (schema.$ref && schema.type === 'null') {
      const name = schema.$ref.split('/').pop();
      return ts.factory.createUnionTypeNode([
        ts.factory.createIndexedAccessTypeNode(
          ts.factory.createIndexedAccessTypeNode(
            ts.factory.createTypeReferenceNode('components'),
            ts.factory.createLiteralTypeNode(ts.factory.createStringLiteral('schemas')),
          ),
          ts.factory.createLiteralTypeNode(ts.factory.createStringLiteral(name)),
        ),
        NULL,
      ]);
    }
    return undefined;
  },
});

const header = '// Sinh tự động từ openapi.json bằng `pnpm gen:api`. Không sửa tay.\n\n';
await writeFile(
  new URL('../src/shared/lib/api-schema.d.ts', import.meta.url),
  header + astToString(ast),
);
