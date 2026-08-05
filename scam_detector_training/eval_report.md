# Scam Detector — Robustness & Generalization Report

Dataset: 6720 messages, 12 languages, 14 categories.

Held-out templates (never trained on, any language): ['casual_chat', 'job_scam', 'legit_kyc_reminder', 'lottery_scam']

Held-out languages (never trained on, any template): ['sw', 'ta']

| Model | Eval set | Clean F1 | Perturbed F1 | F1 Drop |
|---|---|---|---|---|
| Word TF-IDF | in_distribution | 1.000 | 1.000 | 0.000 |
| Word TF-IDF | held_out_templates | 1.000 | 0.889 | 0.111 |
| Word TF-IDF | held_out_languages | 1.000 | 0.971 | 0.029 |
| Char n-gram (hashed) | in_distribution | 1.000 | 1.000 | 0.000 |
| Char n-gram (hashed) | held_out_templates | 0.843 | 0.772 | 0.071 |
| Char n-gram (hashed) | held_out_languages | 0.955 | 0.932 | 0.022 |
