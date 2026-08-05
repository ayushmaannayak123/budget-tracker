"""
Generates the synthetic multilingual code-mixed dataset: scam messages across 8 categories,
legit messages across 6 categories (including deliberate "near-miss" legit messages that use
scam-adjacent vocabulary like OTP/KYC in benign contexts, per the source doc's recommendation).

Output: raw_dataset.csv with columns: text, label (scam/legit), language, category
"""
import csv
import random

from languages import LANGUAGES

random.seed(42)

BANKS = ["HDFC Bank", "ICICI Bank", "SBI", "Chase", "Barclays", "Absa", "BDO", "Garanti BBVA", "Sberbank", "Banorte"]
SENDER_APPS = ["Google Pay", "PhonePe", "Paytm", "M-Pesa", "GCash", "PayPal", "Yandex Money"]

SCAM_TEMPLATES = [
    ("otp_phishing", "{greeting} Your OTP {otp} will expire in {hours} minutes. {urgent}, {share} the OTP {warning}"),
    ("kyc_scam", "{greeting} Your KYC verification is pending. {click}: {link} {warning}"),
    ("refund_scam", "{greeting} You have received a refund of Rs.{amount}. {click} to claim: {link}"),
    ("lottery_scam", "{greeting} Congratulations! You have won Rs.{amount} in a lucky draw. {click}: {link} to claim your prize"),
    ("fake_support", "{greeting} This is {bank} customer care. {share} your UPI PIN to resolve your pending complaint {warning}"),
    ("delivery_scam", "{greeting} Your parcel is on hold at customs. Pay Rs.{small_amount} fee here: {link}"),
    ("job_scam", "{greeting} Earn Rs.{amount} daily working from home. Registration fee required: {link}"),
    ("suspension_threat", "{greeting} Your {bank} account will be suspended in {hours} hours. {verify} now: {link}"),
]

LEGIT_TEMPLATES = [
    ("real_otp", "Your OTP for login is {otp}. Valid for {hours} minutes. Do not share this OTP with anyone. - {bank}"),
    ("real_debit_alert", "Rs.{amount} debited from your account ending {last4} on {date}. Available balance Rs.{balance}. - {bank}"),
    ("real_delivery", "Your order #{order_id} has been shipped and will arrive by {date}."),
    ("casual_chat", "{casual_send} the Rs.{amount} for dinner tomorrow, {closing}"),
    ("legit_support", "Thank you for contacting {bank} support. Your ticket #{ticket_id} has been resolved."),
    ("legit_kyc_reminder", "Please complete your KYC update at your nearest branch or official app before {date} to avoid service disruption. - {bank}"),
]


def _fill_common_slots():
    return {
        "otp": str(random.randint(100000, 999999)),
        "hours": str(random.choice([1, 2, 6, 12, 24])),
        "amount": str(random.choice([500, 1200, 2500, 5000, 9999, 15000])),
        "small_amount": str(random.choice([49, 99, 149, 199])),
        "bank": random.choice(BANKS),
        "link": random.choice(["bit.ly/" + str(random.randint(1000, 9999)), "tinyurl.com/verify" + str(random.randint(10, 99))]),
        "last4": str(random.randint(1000, 9999)),
        "date": f"{random.randint(1,28):02d}-{random.randint(1,12):02d}-2026",
        "balance": str(random.choice([2300, 8700, 15400, 42000])),
        "order_id": str(random.randint(100000, 999999)),
        "ticket_id": str(random.randint(10000, 99999)),
    }


def generate_dataset(per_template_variants=8):
    rows = []
    for lang_code, phrases in LANGUAGES.items():
        for category, template in SCAM_TEMPLATES:
            for _ in range(per_template_variants):
                slots = _fill_common_slots()
                slots["greeting"] = phrases["greeting"]
                slots["urgent"] = random.choice(phrases["urgent"])
                slots["click"] = phrases["click"]
                slots["verify"] = phrases["verify"]
                slots["share"] = phrases["share"]
                slots["warning"] = phrases["warning"]
                text = template.format(**slots)
                rows.append({"text": text, "label": "scam", "language": lang_code, "category": category})

        for category, template in LEGIT_TEMPLATES:
            for _ in range(per_template_variants):
                slots = _fill_common_slots()
                slots["closing"] = phrases["closing"]
                slots["casual_send"] = phrases["casual_send"]
                text = template.format(**slots)
                rows.append({"text": text, "label": "legit", "language": lang_code, "category": category})

    random.shuffle(rows)
    return rows


if __name__ == "__main__":
    rows = generate_dataset(per_template_variants=40)
    with open("raw_dataset.csv", "w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=["text", "label", "language", "category"])
        writer.writeheader()
        writer.writerows(rows)

    print(f"Generated {len(rows)} rows across {len(LANGUAGES)} languages")
    print(f"Scam: {sum(1 for r in rows if r['label']=='scam')}, Legit: {sum(1 for r in rows if r['label']=='legit')}")
