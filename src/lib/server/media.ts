const env=process.env;
import {
  S3Client,
  GetObjectCommand,
  PutObjectCommand,
  DeleteObjectCommand,
} from "@aws-sdk/client-s3";
import { getSignedUrl } from "@aws-sdk/s3-request-presigner";
import sharp from "sharp";
import { HTTPException } from "hono/http-exception";
const Bucket = env.R2_BUCKET;
const storage =
  Bucket &&
  env.R2_ACCOUNT_ID &&
  env.R2_ACCESS_KEY_ID &&
  env.R2_SECRET_ACCESS_KEY
    ? new S3Client({
        region: "auto",
        endpoint: "https://" + env.R2_ACCOUNT_ID + ".r2.cloudflarestorage.com",
        credentials: {
          accessKeyId: env.R2_ACCESS_KEY_ID,
          secretAccessKey: env.R2_SECRET_ACCESS_KEY,
        },
      })
    : null;
export const enabled = !!storage;
export async function upload(file: File, folder: string) {
  if (!storage)
    throw new HTTPException(503, { message: "Storage is unavailable" });
  const image = sharp(Buffer.from(await file.arrayBuffer()), {
    limitInputPixels: 25000000,
  });
  const metadata = await image.metadata().catch(() => null);
  if (!metadata || !["jpeg", "png", "webp"].includes(metadata.format))
    throw new HTTPException(400, {
      message: "Choose a JPEG, PNG or WebP image up to 25 megapixels.",
    });
  const Key = folder + "/" + crypto.randomUUID() + ".webp";
  const Body = await image
    .rotate()
    .resize(1440, 1440, { fit: "inside", withoutEnlargement: true })
    .webp({ quality: 82 })
    .toBuffer();
  await storage.send(
    new PutObjectCommand({ Bucket, Key, Body, ContentType: "image/webp" }),
  );
  return Key;
}
export async function readImage(Key: string, folder: string) {
  if (storage && Key?.startsWith(folder + "/"))
    return getSignedUrl(storage, new GetObjectCommand({ Bucket, Key }), {
      expiresIn: 600,
    });
}
export async function removeImage(Key: string, folder: string) {
  if (storage && Key?.startsWith(folder + "/"))
    await storage.send(new DeleteObjectCommand({ Bucket, Key }));
}
