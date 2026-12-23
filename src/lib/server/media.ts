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
const Bucket = env.B2_BUCKET;
const Endpoint = env.B2_ENDPOINT || "https://s3.eu-central-003.backblazeb2.com";
const storage =
  Bucket &&
  env.B2_KEY_ID &&
  env.B2_APPLICATION_KEY
    ? new S3Client({
        region: env.B2_REGION || "eu-central-003",
        endpoint: Endpoint,
        credentials: {
          accessKeyId: env.B2_KEY_ID,
          secretAccessKey: env.B2_APPLICATION_KEY,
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
