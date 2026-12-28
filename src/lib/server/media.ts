import type { SupabaseClient } from "@supabase/supabase-js";
const bucket = "campus-images";
const fallback = (path: string) => /\/sb-[a-f0-9-]{36}\.webp$/.test(path);
export async function signCovers(db: SupabaseClient, paths: string[]) {
  const keys = [...new Set(paths.filter(fallback))];
  const urls = new Map<string, string>();
  if (keys.length) {
    const { data } = await db.storage.from(bucket).createSignedUrls(keys, 600);
    for (const item of data || [])
      if (item.path && item.signedUrl) urls.set(item.path, item.signedUrl);
  }
  return urls;
}
const env = process.env;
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
const rawEndpoint = env.B2_ENDPOINT || "s3.eu-central-003.backblazeb2.com";
const Endpoint = rawEndpoint.startsWith("http")
  ? rawEndpoint
  : "https://" + rawEndpoint;
const storage =
  Bucket && env.B2_KEY_ID && env.B2_APPLICATION_KEY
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
export async function upload(db: SupabaseClient, file: File, folder: string) {
  // Chat photos use the private Supabase image bucket when object storage is not set.
  const image = sharp(Buffer.from(await file.arrayBuffer()), {
    limitInputPixels: 25000000,
  });
  const metadata = await image.metadata().catch(() => null);
  if (!metadata || !["jpeg", "png", "webp"].includes(metadata.format))
    throw new HTTPException(400, {
      message: "Choose a JPEG, PNG or WebP image up to 25 megapixels.",
    });
  const isChat = folder.endsWith("/chat");
  const Key = folder + (storage ? "/" : "/sb-") + crypto.randomUUID() + ".webp";
  // Chat photos sit in phone bubbles, so 1280 px is sharp enough.
  // WebP quality 76 keeps each photo near 60-140 KB with little visible loss.
  const Body = await image
    .rotate()
    .resize(isChat ? 1280 : 1440, isChat ? 1280 : 1440, {
      fit: "inside",
      withoutEnlargement: true,
    })
    .webp({ quality: isChat ? 76 : 80, effort: 5, smartSubsample: true })
    .toBuffer();
  if (!storage) {
    const { error } = await db.storage
      .from(bucket)
      .upload(Key, Body, { contentType: "image/webp", upsert: false });
    if (error)
      throw new HTTPException(503, {
        message:
          "Could not save the image. Please retry or choose a different photo.",
      });
    return Key;
  }
  await storage.send(
    new PutObjectCommand({ Bucket, Key, Body, ContentType: "image/webp" }),
  );
  return Key;
}
export async function readImage(
  Key: string,
  folder: string,
  urls?: Map<string, string>,
) {
  if (Key?.startsWith(folder + "/") && fallback(Key)) return urls?.get(Key);
  if (storage && Key?.startsWith(folder + "/"))
    return getSignedUrl(storage, new GetObjectCommand({ Bucket, Key }), {
      expiresIn: 600,
    });
}
export async function removeImage(
  db: SupabaseClient,
  Key: string,
  folder: string,
) {
  if (Key?.startsWith(folder + "/") && fallback(Key)) {
    await db.storage.from(bucket).remove([Key]);
    return;
  }
  if (storage && Key?.startsWith(folder + "/"))
    await storage.send(new DeleteObjectCommand({ Bucket, Key }));
}
