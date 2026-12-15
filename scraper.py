import json
import os
import random
import re
import time
from datetime import datetime, timezone, timedelta
import requests
from google_play_scraper import app as gplay_app, search as gplay_search

# Memuat file .env lokal secara otomatis jika tersedia
if os.path.exists(".env"):
    with open(".env", "r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if line and not line.startswith("#") and "=" in line:
                k, v = line.split("=", 1)
                os.environ.setdefault(k.strip(), v.strip().strip('"').strip("'"))

# Konfigurasi Waktu WIB (UTC+7)
WIB = timezone(timedelta(hours=7))

# File Database
SEEN_FILE = "data/seen_items.json"
LATEST_FILE = "data/latest_items.json"

# Rentang hari bertingkat untuk Baru Rilis (7 hari -> 30 hari -> 90 hari)
TAHAP_RENTANG_HARI = [7, 30, 90]

# Mapping nama bulan Indonesia & Inggris
BULAN_MAP = {
    "jan": 1, "januari": 1, "january": 1,
    "feb": 2, "februari": 2, "february": 2,
    "mar": 3, "maret": 3, "march": 3,
    "apr": 4, "april": 4,
    "mei": 5, "may": 5,
    "jun": 6, "juni": 6, "june": 6,
    "jul": 7, "juli": 7, "july": 7,
    "agu": 8, "agustus": 8, "aug": 8, "august": 8,
    "sep": 9, "sept": 9, "september": 9,
    "okt": 10, "oktober": 10, "oct": 10, "october": 10,
    "nov": 11, "november": 11,
    "des": 12, "desember": 12, "dec": 12, "december": 12
}

# Konfigurasi Target Pencarian
TARGETS = {
    "game": {
        "baru_rilis": "new android games 2026",
        "pre_register": "pre-registration android games",
        "early_access": "early access android games"
    },
    "aplikasi": {
        "baru_rilis": "new android apps 2026",
        "pre_register": "pre-registration android apps",
        "early_access": "early access android apps"
    }
}

DISCORD_WEBHOOK_URL = os.environ.get("DISCORD_WEBHOOK_URL", "")


def load_json(filepath, default_data):
    if not os.path.exists(filepath):
        return default_data
    try:
        with open(filepath, "r", encoding="utf-8") as f:
            return json.load(f)
    except Exception:
        return default_data


def save_json(filepath, data):
    os.makedirs(os.path.dirname(filepath), exist_ok=True)
    with open(filepath, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)


def jeda_aman():
    time.sleep(random.uniform(2.5, 5.0))


def parse_tanggal_rilis(released_str):
    if not released_str:
        return None
    teks = released_str.lower().replace(",", "").strip()
    bagian = teks.split()
    if len(bagian) < 3:
        return None

    try:
        if bagian[0].isdigit():
            hari = int(bagian[0])
            bulan = BULAN_MAP.get(bagian[1])
            tahun = int(bagian[2])
        elif bagian[1].isdigit():
            bulan = BULAN_MAP.get(bagian[0])
            hari = int(bagian[1])
            tahun = int(bagian[2])
        else:
            return None

        if not bulan:
            return None
        return datetime(tahun, bulan, hari, tzinfo=WIB)
    except Exception:
        return None


def hitung_umur_rilis_hari(released_str, waktu_sekarang):
    tgl_rilis = parse_tanggal_rilis(released_str)
    if not tgl_rilis:
        return None
    selisih = (waktu_sekarang - tgl_rilis).days
    return selisih if selisih >= -1 else None


def ekstrak_info_beta_dan_komunitas(description, developer_website):
    desc = description or ""
    obt_match = re.search(r"(?:open beta|obt)[\s:=-]*([a-zA-Z0-9\s,\-–]{4,35})", desc, re.IGNORECASE)
    cbt_match = re.search(r"(?:closed beta|cbt)[\s:=-]*([a-zA-Z0-9\s,\-–]{4,35})", desc, re.IGNORECASE)

    open_beta = obt_match.group(1).strip().split("\n")[0] if obt_match else "Tidak diumumkan"
    closed_beta = cbt_match.group(1).strip().split("\n")[0] if cbt_match else "Tidak diumumkan"

    discord_match = re.search(r"(https?://(?:www\.)?(?:discord\.gg|discord\.com/invite)/[a-zA-Z0-9\-_]+)", desc)
    fb_match = re.search(r"(https?://(?:www\.)?(?:facebook\.com|fb\.com)/[a-zA-Z0-9\.\-_]+)", desc)

    return {
        "open_beta": open_beta,
        "closed_beta": closed_beta,
        "discord_url": discord_match.group(1) if discord_match else "",
        "facebook_url": fb_match.group(1) if fb_match else "",
        "website_url": developer_website or ""
    }


def cek_apakah_game(detail):
    genre_id = (detail.get("genreId") or "").upper()
    if genre_id.startswith("GAME_"):
        return True
    for cat in (detail.get("categories") or []):
        cat_id = (cat.get("id") or "").upper()
        if cat_id.startswith("GAME_") or cat_id == "GAME":
            return True
    return False


def kirim_discord(item, main_type, sub_type, label_rentang=""):
    if not DISCORD_WEBHOOK_URL:
        print("  [!] Peringatan: DISCORD_WEBHOOK_URL kosong, notifikasi tidak terkirim.")
        return

    kategori_utama = "🎮 GAME" if main_type == "game" else "📱 APLIKASI"
    sub_kategori = {
        "baru_rilis": f"Baru Rilis ({label_rentang})" if label_rentang else "Baru Rilis",
        "pre_register": "Pre-Register",
        "early_access": "Early Access"
    }.get(sub_type, sub_type)

    warna = 3066993 if sub_type == "baru_rilis" else (3447003 if sub_type == "pre_register" else 15105570)

    # Susun tautan resmi + video trailer jika tersedia
    video_items = [m for m in item.get("media", []) if m.get("type") == "video"]
    image_items = [m for m in item.get("media", []) if m.get("type") == "image"][:4]

    links = [f"[Google Play Store]({item['playstore_url']})"]
    if video_items:
        links.append(f"[🎬 Video Trailer]({video_items[0]['url']})")
    if item["discord_url"]:
        links.append(f"[Official Discord]({item['discord_url']})")
    if item["facebook_url"]:
        links.append(f"[Facebook Page]({item['facebook_url']})")
    if item["website_url"]:
        links.append(f"[Official Website]({item['website_url']})")

    embed_utama = {
        "author": {
            "name": f"{kategori_utama}  •  {sub_kategori}"
        },
        "title": item["title"],
        "url": item["playstore_url"],
        "description": (
            f"**Developer:** {item['developer']}\n"
            f"**Genre:** {item['genre']}  •  **Rating:** {item['score']}\n\n"
            f"{item['summary'][:180]}...\n\n"
            f"**Tautan Resmi:** {'  •  '.join(links)}"
        ),
        "color": warna,
        "thumbnail": {"url": item["icon"]},
        "fields": [
            {"name": "Kategori", "value": f"{'Game' if main_type == 'game' else 'Aplikasi'} ({sub_kategori})", "inline": True},
            {"name": "Terdeteksi Radar", "value": item["detected_at"], "inline": True},
            {"name": "Rilis Perdana", "value": item["released_date"], "inline": True},
            {"name": "Open Beta", "value": item["open_beta"], "inline": True},
            {"name": "Closed Beta", "value": item["closed_beta"], "inline": True}
        ],
        "footer": {"text": "Day-1 Radar Bot • Region ID"}
    }

    # Tambahkan maksimal 4 screenshot sebagai galeri dalam 1 kartu Discord (syarat: url sama)
    embeds = [embed_utama]
    if image_items:
        embed_utama["image"] = {"url": image_items[0]["url"]}
        for extra_img in image_items[1:]:
            embeds.append({
                "url": item["playstore_url"],
                "image": {"url": extra_img["url"]}
            })

    try:
        res = requests.post(DISCORD_WEBHOOK_URL, json={"embeds": embeds}, timeout=10)
        if res.status_code not in (200, 204):
            print(f"  [!] Discord menolak pesan (Status {res.status_code}): {res.text}")
    except Exception as e:
        print(f"  [!] Gagal kirim Discord: {e}")


def jalankan_radar():
    now_dt = datetime.now(WIB)
    now_str = now_dt.strftime("%d %b %Y, %H:%M WIB")
    print(f"[{now_str}] Memulai pemindaian Day-1 Radar (Bertingkat: 7 -> 30 -> 90 hari)...")

    seen_items = load_json(SEEN_FILE, {})
    latest_data = load_json(LATEST_FILE, {
        "last_updated": now_str,
        "game": {"baru_rilis": [], "pre_register": [], "early_access": []},
        "aplikasi": {"baru_rilis": [], "pre_register": [], "early_access": []}
    })
    latest_data["last_updated"] = now_str

    item_baru_ditemukan = 0

    for main_type, categories in TARGETS.items():
        for sub_type, query in categories.items():
            print(f"Memindai: {main_type.upper()} -> {sub_type}...")
            try:
                hasil_cari = gplay_search(query, lang="id", country="id", n_hits=15)
            except Exception as e:
                print(f"Error pencarian {main_type}/{sub_type}: {e}")
                jeda_aman()
                continue

            jeda_aman()

            kandidat_valid = []

            for entry in hasil_cari:
                app_id = entry.get("appId")
                if not app_id:
                    continue

                unique_key = f"{main_type}_{sub_type}_{app_id}"
                if unique_key in seen_items:
                    continue

                try:
                    detail = gplay_app(app_id, lang="id", country="id")
                    jeda_aman()
                except Exception as e:
                    print(f"Gagal ambil detail {app_id}: {e}")
                    jeda_aman()
                    continue

                is_game = cek_apakah_game(detail)
                if main_type == "game" and not is_game:
                    continue
                if main_type == "aplikasi" and is_game:
                    continue

                prereg = detail.get("preregister", False)
                early = detail.get("earlyAccessEnabled", False)
                released_str = detail.get("released") or ""
                umur_hari = hitung_umur_rilis_hari(released_str, now_dt)

                if sub_type == "pre_register" and not prereg:
                    continue
                if sub_type == "early_access" and not early:
                    continue
                if sub_type == "baru_rilis":
                    if prereg or early or umur_hari is None or umur_hari > 90:
                        continue

                ekstra = ekstrak_info_beta_dan_komunitas(
                    detail.get("description", ""),
                    detail.get("developerWebsite", "")
                )

                media_preview = []
                if detail.get("video"):
                    media_preview.append({"type": "video", "url": detail.get("video"), "thumbnail": detail.get("headerImage") or detail.get("icon")})
                for ss in (detail.get("screenshots") or [])[:6]:
                    media_preview.append({"type": "image", "url": ss, "thumbnail": ss})

                item_obj = {
                    "app_id": app_id,
                    "title": detail.get("title", "Tanpa Judul"),
                    "developer": detail.get("developer", "Unknown"),
                    "genre": detail.get("genre", "-"),
                    "score": f"{round(detail.get('score') or 0, 1)} ★" if detail.get("score") else "Baru",
                    "icon": detail.get("icon", ""),
                    "summary": detail.get("summary", ""),
                    "playstore_url": detail.get("url", f"https://play.google.com/store/apps/details?id={app_id}"),
                    "detected_at": now_str,
                    "released_date": released_str or ("Segera Rilis (Pre-Register)" if prereg else "Baru Rilis"),
                    "open_beta": ekstra["open_beta"],
                    "closed_beta": ekstra["closed_beta"],
                    "discord_url": ekstra["discord_url"],
                    "facebook_url": ekstra["facebook_url"],
                    "website_url": ekstra["website_url"],
                    "media": media_preview,
                    "_umur_hari": umur_hari if umur_hari is not None else 999
                }
                kandidat_valid.append((unique_key, item_obj))

            # Logika bertingkat 7 -> 30 -> 90 hari khusus untuk Baru Rilis
            terpilih = []
            label_rentang = ""
            if sub_type == "baru_rilis":
                for batas_hari in TAHAP_RENTANG_HARI:
                    cocok = [k for k in kandidat_valid if k[1]["_umur_hari"] <= batas_hari]
                    if cocok:
                        terpilih = cocok
                        label_rentang = f"{batas_hari} Hari Terakhir"
                        print(f"  -> Menggunakan rentang: {label_rentang} ({len(terpilih)} item)")
                        break
            else:
                terpilih = kandidat_valid

            for unique_key, item_obj in terpilih:
                item_obj.pop("_umur_hari", None)
                latest_data[main_type][sub_type].insert(0, item_obj)
                latest_data[main_type][sub_type] = latest_data[main_type][sub_type][:25]

                seen_items[unique_key] = now_str
                item_baru_ditemukan += 1

                print(f"  [+] Baru ditemukan: {item_obj['title']} ({main_type}/{sub_type}) | Rilis: {item_obj['released_date']}")
                kirim_discord(item_obj, main_type, sub_type, label_rentang)

    save_json(SEEN_FILE, seen_items)
    save_json(LATEST_FILE, latest_data)
    print(f"Selesai! Total temuan baru: {item_baru_ditemukan}")


if __name__ == "__main__":
    jalankan_radar()