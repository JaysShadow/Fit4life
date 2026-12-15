// Fit & Focus: sends a push alert to the other person when a win, message or
// reaction is added. Called by a database trigger (see alerts.sql), never by the app.
import webpush from "npm:web-push@3.6.7";

const env = (k: string) => Deno.env.get(k) ?? "";
webpush.setVapidDetails(env("VAPID_SUBJECT") || "mailto:fit4life@example.com", env("VAPID_PUBLIC"), env("VAPID_PRIVATE"));

const EV: Record<string, string> = {
  steps: "Finished 10,000 steps 👟", squats: "Finished 300 squats 💪", gym: "Went to the gym 🏋️", gym50: "Hit 50 gym hours 🏋️",
  day: "Finished a full day · +₹600 🎉", hat: "Hit a hat-trick · +₹100 🔥", nyk: "Won the Nykaa voucher 🎁",
  lvr: "Won the Nykaa ₹10,000 squats voucher 🎁", phone: "Won the iPhone challenge 📱",
};
const RX: Record<string, string> = { heart: "❤️", clap: "👏", fire: "🔥" };

function message(coll: string, d: any): string {
  if (coll === "reacts") return `${RX[d.e] ?? "❤️"} Reacted to your update`;
  if (d.type === "msg") return (d.reply ? "↩ " : "") + String(d.text ?? "").slice(0, 140);
  if (d.kind === "gym" && d.hrs) return `Logged ${d.hrs} ${Number(d.hrs) === 1 ? "hr" : "hrs"} at the gym 🏋️`;
  if (d.kind === "tier") return `Reached ${d.n} full days · ₹${Number(d.amt).toLocaleString("en-IN")} bonus 🏆`;
  return EV[d.kind] ?? "New update on the cheer wall";
}

Deno.serve(async (req) => {
  if (req.method !== "POST" || req.headers.get("x-hook-secret") !== env("HOOK_SECRET")) return new Response("no", { status: 401 });
  const { coll, data, subs } = await req.json();
  const payload = JSON.stringify({ title: data?.by || "Fit & Focus", body: message(coll, data ?? {}), tag: coll + ":" + (data?.item ?? data?.kind ?? Date.now()) });
  const res = await Promise.allSettled((subs ?? []).map((s: any) => webpush.sendNotification(s, payload, { TTL: 86400, urgency: "high" })));
  const gone = res.map((r, i) => r.status === "rejected" && [404, 410].includes((r as any).reason?.statusCode) ? subs[i].endpoint : null).filter(Boolean);
  return Response.json({ sent: res.filter((r) => r.status === "fulfilled").length, gone });
});
