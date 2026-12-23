"""
Builds Shobdik's next-word model (dict/<lang>.ngram) from plain-text corpora.

Usage: python -I tools/build_ngram.py <lang> <dict.txt> <out.ngram> <weight>:<source> ...
  source: *.parquet (column "text", Wikipedia) or *.tsv.bz2 (Tatoeba: id, lang, sentence)

Format (little-endian), read by NextWordModel.kt:
  "SNG1" u16 version=1, u8 kBi, u8 kTri, u32 vocab, u32 bigrams, u32 trigrams, u32 vocabBytes
  vocab: UTF-8 words joined by '\n' (id 0 = "<s>", start of sentence), padded to an even length
  bigram records:  u16 w1,      kBi  x u16 next  (sorted by w1; 0xFFFF = empty)
  trigram records: u16 w1, w2,  kTri x u16 next  (sorted by w1, w2)
"""
import sys, site, re, bz2, struct, collections
sys.path.append(site.getusersitepackages())
import numpy as np
import pyarrow.parquet as pq

K_BI, K_TRI = 16, 6
MAX_VOCAB = 60000
MAX_TRI_CONTEXTS = 250000
EMPTY = 0xFFFF

lang, dict_path, out_path = sys.argv[1], sys.argv[2], sys.argv[3]
sources = [(float(a.split(':', 1)[0]), a.split(':', 1)[1]) for a in sys.argv[4:]]

if lang == 'bn':
    DECOMP = {'\u09dc': '\u09a1\u09bc', '\u09dd': '\u09a2\u09bc', '\u09df': '\u09af\u09bc'}
    def canon(w):
        for k, v in DECOMP.items():
            w = w.replace(k, v)
        return w.replace('\u200c', '').replace('\u200d', '')
    # Bangla letters and signs, without digits (U+09E6-09EF) and dandas (U+0964-0965).
    TOKEN = re.compile('[\u0980-\u09e5\u09f0-\u09ff\u200c\u200d]+|[^\\s\u0980-\u09ff]')
    def is_word(t): return '\u0980' <= t[0] <= '\u09ff'
else:
    def canon(w): return w.lower()
    TOKEN = re.compile(r"[A-Za-z]+(?:'[A-Za-z]+)*|[^\sA-Za-z]")
    def is_word(t): return t[0].isascii() and t[0].isalpha()

# ---- the keyboard's own word list decides what may be suggested
dict_words = []
for line in open(dict_path, encoding='utf-8'):
    line = line.strip()
    if line and not line.startswith('#'):
        dict_words.append(line)
dict_keys = {canon(w) for w in dict_words}
# Tatoeba's stock characters would otherwise be suggested everywhere.
dict_keys -= {'tom', 'mary'}
dict_keys -= set(['টম', 'টমকে', 'টমের', 'টমও', 'টমই', 'টমেরও', 'টমকেও', 'টমর', 'টমরও', 'মেরি', 'মেরিকে', 'মেরিের', 'মেরিও', 'মেরিই', 'মেরিেরও', 'মেরিকেও', 'মেরির', 'মেরিরও'])  # Tom and Mary in Tatoeba's Bangla

def texts():
    for weight, src in sources:
        if src.endswith('.parquet'):
            f = pq.ParquetFile(src)
            for batch in f.iter_batches(columns=['text'], batch_size=2000):
                for t in batch.column(0).to_pylist():
                    yield weight, t
        else:
            with bz2.open(src, 'rt', encoding='utf-8') as f:
                for line in f:
                    p = line.rstrip('\n').split('\t')
                    if len(p) >= 3:
                        yield weight, p[2]

def sentences(text):
    """Runs of words; any punctuation or line break ends a run."""
    run = []
    for tok in TOKEN.findall(text):
        if is_word(tok):
            run.append(tok)
        else:
            if run: yield run, True
            run = []
    if run: yield run, True

# ---- pass 1: word counts and the commonest spelling of each word
print('pass 1', flush=True)
counts = collections.Counter()
surface = collections.defaultdict(collections.Counter)
for weight, text in texts():
    for run, _ in sentences(text):
        for w in run:
            k = canon(w)
            if k in dict_keys:
                counts[k] += weight
                if lang == 'en': surface[k][w] += 1
vocab = ['<s>'] + [k for k, c in counts.most_common(MAX_VOCAB) if c >= 2]
vid = {k: i for i, k in enumerate(vocab)}
def shown(k):
    if lang == 'en' and surface[k]:
        # "i" is always "I"; otherwise the commonest form, but not a sentence-start capital.
        if k == 'i': return 'I'
        forms = surface[k].most_common()
        low = surface[k].get(k, 0)
        top, n = forms[0]
        return top if top != k and n > 3 * low and not top.isupper() else k
    return k
print('vocab', len(vocab), flush=True)

# ---- pass 2: bigram and trigram counts as packed integers
print('pass 2', flush=True)
bi_codes, bi_w, tri_codes, tri_w = [], [], [], []
buf_b, buf_bw, buf_t, buf_tw = [], [], [], []
def shrink(codes, weights):
    """Counts each distinct n-gram once, to keep memory down."""
    u, inv = np.unique(codes, return_inverse=True)
    return u, np.bincount(inv, weights=weights).astype(np.float32)
def flush():
    # Each chunk is counted right away; only distinct n-grams are kept between chunks.
    if buf_b:
        u, c = shrink(np.array(buf_b, dtype=np.int64), np.array(buf_bw, dtype=np.float32))
        bi_codes.append(u); bi_w.append(c)
    if buf_t:
        u, c = shrink(np.array(buf_t, dtype=np.int64), np.array(buf_tw, dtype=np.float32))
        tri_codes.append(u); tri_w.append(c)
    buf_b.clear(); buf_bw.clear(); buf_t.clear(); buf_tw.clear()
    # Merge the chunks every so often so the list does not grow without bound.
    for codes, ws in ((bi_codes, bi_w), (tri_codes, tri_w)):
        if len(codes) > 8:
            u, c = shrink(np.concatenate(codes), np.concatenate(ws))
            codes[:] = [u]; ws[:] = [c]
n = 0
for weight, text in texts():
    for run, _ in sentences(text):
        ids = [0] + [vid.get(canon(w), -1) for w in run]
        for i in range(1, len(ids)):
            c, b = ids[i], ids[i - 1]
            if c < 0 or b < 0: continue
            buf_b.append(b * 65536 + c); buf_bw.append(weight)
            if i >= 2 and ids[i - 2] >= 0:
                buf_t.append((ids[i - 2] * 65536 + b) * 65536 + c); buf_tw.append(weight)
    n += 1
    if len(buf_t) > 2_000_000: flush()
flush()
print('texts', n, flush=True)

def reduce(codes, weights):
    codes = np.concatenate(codes); weights = np.concatenate(weights)
    u, inv = np.unique(codes, return_inverse=True)
    return u, np.bincount(inv, weights=weights)

bu, bc = reduce(bi_codes, bi_w); del bi_codes, bi_w
tu, tc = reduce(tri_codes, tri_w); del tri_codes, tri_w
print('distinct bigrams', len(bu), 'trigrams', len(tu), flush=True)

# ---- prune: top nexts per context
def top_lists(ctx, nxt, cnt, k, min_count):
    keep = cnt >= min_count
    ctx, nxt, cnt = ctx[keep], nxt[keep], cnt[keep]
    order = np.lexsort((-cnt, ctx))  # by context, then most common first
    ctx, nxt, cnt = ctx[order], nxt[order], cnt[order]
    out = {}
    starts = np.flatnonzero(np.r_[True, ctx[1:] != ctx[:-1]])
    ends = np.r_[starts[1:], len(ctx)]
    for s, e in zip(starts, ends):
        out[int(ctx[s])] = ([int(x) for x in nxt[s:min(e, s + k)]], float(cnt[s:e].sum()))
    return out

bigrams = top_lists(bu // 65536, bu % 65536, bc, K_BI, 2)
tri = top_lists(tu // 65536, tu % 65536, tc, K_TRI, 2)
# Keep trigram contexts that are common and say something the bigram list does not.
tri_items = []
for ctx, (nxts, total) in tri.items():
    b = ctx % 65536
    if total < 4: continue
    if nxts == bigrams.get(b, ([], 0))[0][:len(nxts)]: continue
    tri_items.append((total, ctx, nxts))
tri_items.sort(reverse=True)
tri_items = sorted(tri_items[:MAX_TRI_CONTEXTS], key=lambda x: x[1])
print('bigram contexts', len(bigrams), 'trigram contexts', len(tri_items), flush=True)

# ---- write
words = [shown(k) if i else k for i, k in enumerate(vocab)]
vb = '\n'.join(words).encode('utf-8')
if len(vb) % 2: vb += b'\n'
with open(out_path, 'wb') as f:
    f.write(b'SNG1' + struct.pack('<HBBIIII', 1, K_BI, K_TRI, len(vocab), len(bigrams), len(tri_items), len(vb)))
    f.write(vb)
    for a in sorted(bigrams):
        nx = bigrams[a][0] + [EMPTY] * (K_BI - len(bigrams[a][0]))
        f.write(struct.pack('<H' + 'H' * K_BI, a, *nx))
    for _, ctx, nxts in tri_items:
        nx = nxts + [EMPTY] * (K_TRI - len(nxts))
        f.write(struct.pack('<HH' + 'H' * K_TRI, ctx // 65536, ctx % 65536, *nx))
print('wrote', out_path, flush=True)
