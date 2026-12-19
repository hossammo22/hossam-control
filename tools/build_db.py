#!/usr/bin/env python3
"""Builds the Hossam Control code database (assets/db) from Flipper-IRDB
(which also contains the irdb CSV conversions) and the IRremoteESP8266 A/C list.

Usage: build_db.py <Flipper-IRDB dir> <flipper universal tv.ir> <IRremoteESP8266 src dir> <out dir>
"""
import os, re, sys, json, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from parse_ir import parse_ir

FIRDB, UNIV_TV, IRSRC, OUT = sys.argv[1:5]

SUPPORTED = {'NEC', 'NECext', 'NEC42', 'NEC42ext', 'Samsung32', 'RC5', 'RC5X', 'RC6',
             'SIRC', 'SIRC15', 'SIRC20', 'Kaseikyo', 'RCA', 'Pioneer'}

TYPES = ['tv', 'ac', 'stb', 'box', 'fan', 'av', 'dvd', 'projector', 'camera', 'light']

MAIN_DIRS = {
    'TVs': 'tv', 'Monitors': 'tv', 'Cable_Boxes': 'stb', 'DVB-T': 'stb', 'TV_Tuner': 'stb',
    'Streaming_Devices': 'box', 'Fans': 'fan', 'Audio_and_Video_Receivers': 'av',
    'SoundBars': 'av', 'Speakers': 'av', 'DVD_Players': 'dvd', 'Blu-Ray': 'dvd',
    'Projectors': 'projector', 'Cameras': 'camera', 'LED_Lighting': 'light',
}

# ---------- button name normalisation ----------
ALIAS = {
    'power': ['power', 'power_toggle', 'on_off', 'onoff', 'on/off', 'standby', 'pwr', 'tv_power', 'power_on/off', 'standby/on', 'power_onoff', 'stand_by'],
    'power_on': ['power_on', 'on', 'pwr_on', 'poweron'],
    'power_off': ['power_off', 'off', 'pwr_off', 'poweroff'],
    'mute': ['mute', 'muting', 'av_mute', 'mute_toggle'],
    'vol_up': ['vol_up', 'vol+', 'volume_up', 'vol_plus', 'volume+', 'volup', 'vol_u', 'volumeup', 'v+', 'volume_plus'],
    'vol_dn': ['vol_dn', 'vol-', 'vol_down', 'volume_down', 'vol_minus', 'volume-', 'vol_dwn', 'voldown', 'vol_d', 'volumedown', 'v-', 'volume_minus'],
    'ch_up': ['ch_next', 'ch+', 'ch_up', 'channel_up', 'chan_up', 'ch_plus', 'channel+', 'prog+', 'p+', 'page_up', 'chup', 'program_up', 'pr+'],
    'ch_dn': ['ch_prev', 'ch-', 'ch_down', 'channel_down', 'chan_down', 'ch_minus', 'channel-', 'prog-', 'p-', 'page_down', 'chdown', 'program_down', 'pr-', 'ch_dn'],
    'up': ['up', 'cursor_up', 'arrow_up', 'nav_up', 'up_arrow'],
    'down': ['down', 'cursor_down', 'arrow_down', 'nav_down', 'dwn', 'down_arrow'],
    'left': ['left', 'cursor_left', 'arrow_left', 'nav_left', 'left_arrow'],
    'right': ['right', 'cursor_right', 'arrow_right', 'nav_right', 'right_arrow'],
    'ok': ['ok', 'enter', 'select', 'center', 'confirm', 'ok/enter'],
    'back': ['back', 'return', 'ret', 'last', 'go_back'],
    'exit': ['exit', 'esc', 'quit'],
    'menu': ['menu', 'setup', 'settings', 'setting'],
    'home': ['home', 'smart_hub', 'smart', 'apps', 'my_apps'],
    'source': ['source', 'input', 'sources', 'tv/av', 'av', 'tv_av', 'av/tv', 'tv_video', 'input_select', 'inputs', 'src'],
    'info': ['info', 'display', 'status', 'disp'],
    'guide': ['guide', 'epg', 'tv_guide'],
    'list': ['list', 'ch_list', 'channel_list'],
    'fav': ['fav', 'favorite', 'favourite', 'fav_list'],
    'play': ['play'], 'pause': ['pause'], 'play_pause': ['play_pause', 'play/pause', 'play_pa', 'playpause'],
    'stop': ['stop'], 'rew': ['rewind', 'rew', 'rwd', 'fast_ba', 'backward', 'reverse', 'fast_back', 'rev'],
    'ff': ['forward', 'fast_forward', 'ff', 'fwd', 'fast_fo', 'fastforward', 'fast forward', 'fast_fwd'],
    'prev': ['prev', 'previous', 'skip_back', 'skip_backward', 'skip-'],
    'next': ['next', 'skip_fwd', 'skip_forward', 'skip+'],
    'rec': ['record', 'rec'], 'eject': ['eject', 'open_close', 'open/close'],
    'red': ['red'], 'green': ['green'], 'yellow': ['yellow'], 'blue': ['blue'],
    'netflix': ['netflix'], 'youtube': ['youtube'],
    'sleep': ['sleep'], 'timer': ['timer'],
    'subtitle': ['subtitle', 'subtitles', 'sttl', 'sub', 'cc', 'caption'],
    'audio': ['audio', 'lang', 'language', 'sound', 'mts', 'i/ii'],
    'text': ['text', 'txt', 'teletext'],
    'speed': ['speed', 'fan_speed', 'speed_up', 'fan_up'],
    'speed_dn': ['speed_down', 'fan_down'],
    'osc': ['osc', 'oscillate', 'oscillation', 'swing', 'rotate', 'rotation', 'swing_mode'],
    'mode': ['mode', 'wind', 'natural', 'breeze'],
    'light': ['light', 'led', 'brightness'],
}
for d in '0123456789':
    ALIAS[d] = [d, 'num_' + d, 'key_' + d, 'digit_' + d, 'n' + d]
ALIAS_LOOKUP = {}
for k, vs in ALIAS.items():
    for v in vs:
        ALIAS_LOOKUP.setdefault(v, k)


def norm_key(name):
    n = name.strip().lower().replace(' ', '_')
    if n in ALIAS_LOOKUP:
        return ALIAS_LOOKUP[n]
    n2 = n.replace('_', '')
    for v, k in ALIAS_LOOKUP.items():
        if v.replace('_', '') == n2:
            return k
    return 'x:' + name.strip()[:24]


def hex32(s):
    b = s.split()
    v = 0
    for i, x in enumerate(b[:4]):
        v |= int(x, 16) << (8 * i)
    return v


def encode_sig(s):
    t = s.get('type')
    if t == 'parsed':
        p = s.get('protocol', '')
        if p not in SUPPORTED:
            return None
        try:
            return 'p:%s:%x:%x' % (p, hex32(s['address']), hex32(s['command']))
        except Exception:
            return None
    if t == 'raw':
        try:
            f = int(float(s.get('frequency', '38000')))
            d = [int(float(x)) for x in s.get('data', '').split()]
        except Exception:
            return None
        if len(d) < 6 or len(d) > 1500:
            return None
        if f < 20000 or f > 60000:
            return None
        return 'r:%d:%s' % (f, ','.join(str(x) for x in d))
    return None


def build_version(sigs, model):
    keys = {}
    for s in sigs:
        e = encode_sig(s)
        if not e:
            continue
        k = norm_key(s['name'])
        if k in keys:
            if k.startswith('x:'):
                k2 = k
                i = 2
                while k2 in keys:
                    k2 = '%s #%d' % (k, i); i += 1
                k = k2
            else:
                continue
        keys[k] = e
    if not any(k in keys for k in ('power', 'power_on', 'power_off')):
        # still usable if it has a few known buttons (e.g. vol/ch)
        if len([k for k in keys if not k.startswith('x:')]) < 2:
            return None
    return {'m': model[:60], 'k': keys}


# ---------- brand names ----------
def bkey(name):
    return re.sub(r'[^a-z0-9]', '', name.lower())

BRAND_FIX = {
    'lg': 'LG', 'tcl': 'TCL', 'jvc': 'JVC', 'rca': 'RCA', 'nec': 'NEC', 'awa': 'AWA', 'bbk': 'BBK',
    'samsung': 'Samsung', 'sony': 'Sony', 'sharp': 'Sharp', 'toshiba': 'Toshiba', 'philips': 'Philips',
    'panasonic': 'Panasonic', 'hisense': 'Hisense', 'haier': 'Haier', 'xiaomi': 'Xiaomi', 'finlux': 'Finlux',
    'telefunken': 'Telefunken', 'grundig': 'Grundig', 'vestel': 'Vestel', 'beko': 'Beko', 'starsat': 'Starsat',
}
AR = {
    'samsung': 'سامسونج', 'lg': 'إل جي', 'sony': 'سوني', 'sharp': 'شارب', 'toshiba': 'توشيبا',
    'philips': 'فيليبس', 'panasonic': 'باناسونيك', 'hisense': 'هايسنس', 'tcl': 'تي سي إل',
    'haier': 'هاير', 'xiaomi': 'شاومي', 'telefunken': 'تليفونكن', 'jvc': 'جي في سي', 'grundig': 'جرونديج',
    'thomson': 'طومسون', 'skyworth': 'سكاي وورث', 'changhong': 'تشانج هونج', 'konka': 'كونكا',
    'vestel': 'فيستل', 'beko': 'بيكو', 'nokia': 'نوكيا', 'realme': 'ريلمي', 'roku': 'روكو',
    'amazon': 'أمازون فاير', 'hoho': 'هوهو', 'tornado': 'تورنادو', 'unionaire': 'يونيون إير',
    'fresh': 'فريش', 'elaraby': 'العربي', 'zanussi': 'زانوسي', 'kiriazi': 'كريازي',
    'whitewhale': 'وايت ويل', 'coby': 'كوبي', 'starvision': 'ستار فيجن', 'siera': 'سييرا',
    'alfa': 'ألفا', 'target': 'تارجت', 'nile': 'نايل', 'smart': 'سمارت', 'carrier': 'كارير',
    'miraco': 'ميراكو', 'midea': 'ميديا', 'gree': 'جري', 'daikin': 'دايكن', 'mitsubishi': 'ميتسوبيشي',
    'mitsubishiheavy': 'ميتسوبيشي هيفي', 'hitachi': 'هيتاشي', 'fujitsu': 'فوجيتسو',
    'general': 'جنرال', 'electrolux': 'إلكترولوكس', 'kelon': 'كيلون', 'starsat': 'ستار سات',
    'echolink': 'إيكولينك', 'tiger': 'تايجر', 'finlux': 'فينلوكس', 'pioneer': 'بايونير',
    'denon': 'دينون', 'yamaha': 'ياماها', 'bose': 'بوز', 'epson': 'إبسون', 'benq': 'بنكيو',
    'canon': 'كانون', 'nikon': 'نيكون', 'apple': 'أبل', 'whirlpool': 'ويرلبول', 'york': 'يورك',
    'olympic': 'أوليمبيك', 'kenwood': 'كينوود', 'universal': 'يونيفرسال', 'turbo': 'تيربو',
}
EGYPT = {
    'tv': ['HoHo', 'Tornado', 'Unionaire', 'Fresh', 'El Araby', 'Sharp', 'Toshiba', 'Zanussi', 'Kiriazi',
           'White Whale', 'Coby', 'Star Vision', 'Siera', 'Alfa', 'Target', 'Nile', 'Smart', 'Jac', 'Hyundai'],
    'ac': ['Sharp', 'Carrier', 'Miraco', 'Tornado', 'Unionaire', 'Fresh', 'El Araby', 'Gree', 'Kiriazi',
           'White Whale', 'Zanussi', 'Beko', 'Universal', 'Olympic', 'Hisense', 'Haier', 'Midea', 'TCL'],
    'stb': ['Starsat', 'Echolink', 'Tiger', 'Star Vision', 'Geant', 'Lion Sat', 'Gold Star', 'Mazon', 'Sunplus', 'Truman'],
    'fan': ['Fresh', 'Tornado', 'Unionaire', 'Zanussi', 'Kiriazi', 'Olympic', 'Kenwood'],
    'box': ['Xiaomi', 'Android'],
}
POPULAR = {
    'tv': ['Samsung', 'LG', 'Sony', 'Philips', 'Panasonic', 'Hisense', 'TCL', 'Haier', 'Xiaomi', 'Telefunken',
           'JVC', 'Grundig', 'Thomson', 'Skyworth', 'Changhong', 'Konka', 'Vestel', 'Finlux', 'Beko', 'Nokia',
           'Realme', 'RCA', 'Roku', 'Amazon'],
    'ac': ['Samsung', 'LG', 'Daikin', 'Mitsubishi', 'Panasonic', 'Hitachi', 'Fujitsu', 'Toshiba', 'Midea',
           'Haier', 'Hisense', 'TCL', 'Gree', 'Carrier', 'Sharp', 'General', 'Electrolux', 'Kelon'],
}

def display(name):
    k = bkey(name)
    if k in BRAND_FIX:
        return BRAND_FIX[k]
    n = name.replace('_', ' ').strip()
    if n.isupper() and len(n) > 3:
        n = n.title()
    return n


# ---------- classification for unsorted converted files ----------
KW = [
    ('stb', r'sat|dvb|stb|cable|dss|decoder|pvr|iptv|set.?top|dtv|dvr|tuner|freeview|receiver_sat'),
    ('dvd', r'dvd|blu|bd[_-]|vcr|laser|cd_player|^cd'),
    ('projector', r'project|beamer'),
    ('av', r'amp|receiver|avr|sound|speaker|theat|surround|audio|hifi|stereo|tuner_amp'),
    ('fan', r'\bfan|ventil'),
    ('tv', r'\btv|lcd|led|plasma|monitor|television|tele'),
]
CSV_TYPES = [
    ('tv', r'^(tv|unknown_tv|plasma|monitor|lcd.*|hdtv.*|television|led.*|tv_.*|.*_tv)$'),
    ('stb', r'(satellite|satelite.*|cable.*|dss|dtv.*|set.?top.*|dvr|pvr|stb|digital_receiver)'),
    ('dvd', r'(dvd.*|blu.?ray.*|bd.*)'),
    ('av', r'(receiver|amplifier|pre-amplifier|surround.*|multi-zone.*|.*zone_receiver|processor|soundbar|home_theater.*|mini_system)'),
    ('projector', r'(video_projector|projector)'),
    ('fan', r'(fan|ceiling_fan)'),
]

def classify_by_name(s):
    s = s.lower()
    for t, rx in KW:
        if re.search(rx, s):
            return t
    return None

def classify_by_buttons(keys):
    ks = set(keys)
    if {'power', 'vol_up', 'ch_up'} <= ks and ('source' in ks or '1' in ks):
        return 'tv'
    return None


def main():
    # brand -> type -> list of versions (ordered by source priority)
    data = {t: collections.OrderedDict() for t in TYPES}
    names = {}
    seen = {t: set() for t in TYPES}

    def add(t, brand, ver, prio):
        if not ver:
            return
        sig = json.dumps(ver['k'], sort_keys=True)
        if sig in seen[t]:
            return
        seen[t].add(sig)
        k = bkey(brand)
        if not k:
            return
        names.setdefault(k, collections.Counter())[display(brand)] += (10 if prio == 0 else 1)
        data[t].setdefault(k, []).append((prio, ver))

    # 1. main folders
    for top, t in MAIN_DIRS.items():
        base = os.path.join(FIRDB, top)
        if not os.path.isdir(base):
            continue
        for brand in sorted(os.listdir(base)):
            bdir = os.path.join(base, brand)
            if not os.path.isdir(bdir):
                continue
            for dp, dn, fn in os.walk(bdir):
                for f in sorted(fn):
                    if f.endswith('.ir'):
                        v = build_version(parse_ir(os.path.join(dp, f)), f[:-3].replace('_', ' '))
                        add(t, brand, v, 0)
    # 2. converted CSV (irdb)
    base = os.path.join(FIRDB, '_Converted_', 'CSV')
    for dp, dn, fn in os.walk(base):
        rel = os.path.relpath(dp, base).split(os.sep)
        if len(rel) < 3:
            continue
        brand, dtype = rel[1], rel[2].lower()
        t = None
        for tt, rx in CSV_TYPES:
            if re.match(rx, dtype):
                t = tt; break
        for f in sorted(fn):
            if not f.endswith('.ir'):
                continue
            v = build_version(parse_ir(os.path.join(dp, f)), '%s %s' % (rel[2].replace('_', ' '), f[:-3]))
            tt = t or (classify_by_buttons(v['k']) if v else None)
            if tt:
                add(tt, brand, v, 1)
    # 3. IR_Plus and Pronto conversions (model files without a type)
    for sub in ('IR_Plus', 'Pronto'):
        base = os.path.join(FIRDB, '_Converted_', sub)
        for dp, dn, fn in os.walk(base):
            rel = os.path.relpath(dp, base).split(os.sep)
            if len(rel) < 2:
                continue
            brand = rel[1]
            for f in sorted(fn):
                if not f.endswith('.ir'):
                    continue
                v = build_version(parse_ir(os.path.join(dp, f)), f[:-3].replace('_', ' '))
                if not v:
                    continue
                t = classify_by_name('/'.join(rel[2:] + [f])) or classify_by_buttons(v['k'])
                if t:
                    add(t, brand, v, 2)

    # 4. universal TV power sets (Flipper firmware tv.ir)
    univ = []
    cur = None
    for s in parse_ir(UNIV_TV):
        n = s['name'].lower()
        if n == 'power':
            if cur: univ.append(cur)
            cur = []
        if cur is not None:
            cur.append(s)
    if cur: univ.append(cur)
    univ_versions = []
    for i, group in enumerate(univ):
        v = build_version(group, 'Universal %d' % (i + 1))
        if v:
            univ_versions.append(v)

    os.makedirs(OUT, exist_ok=True)
    index = {}
    total_v = 0
    for t in TYPES:
        if t == 'ac':
            continue
        tdir = os.path.join(OUT, t)
        os.makedirs(tdir, exist_ok=True)
        brands = []
        all_refs = []
        for k, vers in data[t].items():
            vers.sort(key=lambda x: x[0])
            vlist = [v for _, v in vers]
            bid = k
            with open(os.path.join(tdir, bid + '.json'), 'w') as fp:
                json.dump({'v': vlist}, fp, ensure_ascii=False, separators=(',', ':'))
            n = names[k].most_common(1)[0][0]
            brands.append({'id': bid, 'n': n, 'ar': AR.get(k, ''), 'c': len(vlist)})
            total_v += len(vlist)
        byid = {b['id']: b for b in brands}
        # universal sets as hidden brand
        if t == 'tv' and univ_versions:
            with open(os.path.join(tdir, '_univ.json'), 'w') as fp:
                json.dump({'v': univ_versions}, fp, ensure_ascii=False, separators=(',', ':'))
        # family / scan list
        refs = []
        vcache = {k: [v for _, v in vs] for k, vs in data[t].items()}
        if t == 'tv':
            vcache['_univ'] = univ_versions
        seenp = set()
        def pk(r):
            v = vcache.get(r[0], [])
            if r[1] >= len(v): return None
            k = v[r[1]]['k']
            for b in ('power', 'power_off', 'power_on'):
                if b in k: return k[b]
            return json.dumps(k, sort_keys=True)
        def addref(r):
            p = pk(r)
            if p is None or p in seenp: return
            seenp.add(p); refs.append(r)
        if t == 'tv':
            [addref(['_univ', i]) for i in range(len(univ_versions))]
            fam = ['tcl', 'hisense', 'haier', 'skyworth', 'changhong', 'konka', 'xiaomi', 'android', 'sharp',
                   'toshiba', 'samsung', 'lg', 'vestel', 'telefunken', 'finlux', 'grundig', 'beko', 'philips',
                   'sony', 'panasonic', 'jvc', 'akai', 'daewoo', 'thomson', 'tornado', 'coby', 'starwind']
            for f in fam:
                if f in byid:
                    [addref([f, i]) for i in range(byid[f]['c'])]
        # every brand's first versions, in popularity-ish order (by count)
        for b in sorted(brands, key=lambda b: -b['c']):
            for i in range(b['c']):
                addref([b['id'], i])
        with open(os.path.join(tdir, '_scan.json'), 'w') as fp:
            json.dump({'r': refs}, fp, separators=(',', ':'))
        # egyptian/local brands not in data: point to scan family
        sec_eg = []
        for name in EGYPT.get(t, []):
            k = bkey(name)
            if k in byid:
                own = byid[k]
                own['eg'] = 1
                own['ar'] = own['ar'] or AR.get(k, '')
                own['fam'] = 1  # own versions first, then family list
                own['c'] += len(refs)
            else:
                brands.append({'id': k, 'n': name, 'ar': AR.get(k, ''), 'c': len(refs), 'eg': 1, 'ref': '_scan'})
        for name in POPULAR.get(t, []):
            k = bkey(name)
            for b in brands:
                if b['id'] == k:
                    b['pop'] = 1
        brands.sort(key=lambda b: b['n'].lower())
        index[t] = {'brands': brands, 'scan': len(refs)}
        print(t, 'brands', len(brands), 'scan refs', len(refs))

    # A/C catalog from IRremoteESP8266
    index['ac'] = build_ac(IRSRC)
    with open(os.path.join(OUT, 'index.json'), 'w') as fp:
        json.dump(index, fp, ensure_ascii=False, separators=(',', ':'))
    print('total versions', total_v)


# ---------------- A/C ----------------
MODELS = {
    'GREE': [('YAW1F', 1), ('YBOFB', 2), ('YX1FSF', 3)],
    'SHARP_AC': [('A907', 1), ('A903', 3), ('A705', 2)],
    'FUJITSU_AC': [('ARRAH2E', 1), ('ARDB1', 2), ('ARREB1E', 3), ('ARJW2', 4), ('ARRY4', 5), ('ARREW4E', 6)],
    'PANASONIC_AC': [('NKE', 2), ('LKE', 1), ('DKE', 3), ('JKE', 4), ('CKP', 5), ('RKR', 6)],
    'TCL112AC': [('TAC09CHSD', 1), ('GZ055BE1', 2)],
    'LG': [('GE6711AR2853M', 1), ('AKB75215403', 2), ('AKB74955603', 3), ('AKB73757604', 4), ('LG6711A20083V', 5)],
    'LG2': [('GE6711AR2853M', 1), ('AKB75215403', 2), ('AKB74955603', 3), ('AKB73757604', 4), ('LG6711A20083V', 5)],
    'TOSHIBA_AC': [('Remote A', 0), ('Remote B', 1)],
    'HAIER_AC176': [('V9014557_A', 1), ('V9014557_B', 2)],
    'HITACHI_AC1': [('R_LT0541_HTA_A', 1), ('R_LT0541_HTA_B', 2)],
    'MIRAGE': [('KKG9AC1', 1), ('KKG29AC1', 2)],
    'WHIRLPOOL_AC': [('DG11J13A', 1), ('DG11J191', 2)],
    'ARGO': [('SAC_WREM2', 1), ('SAC_WREM3', 2)],
    'VOLTAS': [('122LZF', 1)],
}
FAMILY = {
    'Airton': ['AIRTON'], 'Airwell': ['AIRWELL'], 'Amcor': ['AMCOR'], 'Argo': ['ARGO'], 'Bosch': ['BOSCH144'],
    'Carrier': ['CARRIER_AC64'], 'Coolix': ['COOLIX'], 'Corona': ['CORONA_AC'],
    'Daikin': ['DAIKIN', 'DAIKIN2', 'DAIKIN64', 'DAIKIN128', 'DAIKIN152', 'DAIKIN160', 'DAIKIN176', 'DAIKIN216', 'DAIKIN312'],
    'Delonghi': ['DELONGHI_AC'], 'Ecoclim': ['ECOCLIM'], 'Electra': ['ELECTRA_AC'], 'Eurom': ['EUROM'],
    'Fujitsu': ['FUJITSU_AC'], 'Goodweather': ['GOODWEATHER'], 'Gree': ['GREE'],
    'Haier': ['HAIER_AC', 'HAIER_AC_YRW02', 'HAIER_AC160', 'HAIER_AC176'],
    'Hitachi': ['HITACHI_AC', 'HITACHI_AC1', 'HITACHI_AC264', 'HITACHI_AC296', 'HITACHI_AC344', 'HITACHI_AC424'],
    'Kelon': ['KELON'], 'Kelvinator': ['KELVINATOR'], 'LG': ['LG', 'LG2'], 'Midea': ['MIDEA'], 'Mirage': ['MIRAGE'],
    'Mitsubishi': ['MITSUBISHI_AC', 'MITSUBISHI136', 'MITSUBISHI112'],
    'MitsubishiHeavy': ['MITSUBISHI_HEAVY_152', 'MITSUBISHI_HEAVY_88'], 'Neoclima': ['NEOCLIMA'],
    'Panasonic': ['PANASONIC_AC', 'PANASONIC_AC32'], 'Rhoss': ['RHOSS'], 'Samsung': ['SAMSUNG_AC'],
    'Sanyo': ['SANYO_AC', 'SANYO_AC88'], 'Sharp': ['SHARP_AC'], 'Tcl': ['TCL112AC', 'TEKNOPOINT'],
    'Technibel': ['TECHNIBEL_AC'], 'Teco': ['TECO'], 'Toshiba': ['TOSHIBA_AC'], 'Transcold': ['TRANSCOLD'],
    'Trotec': ['TROTEC', 'TROTEC_3550'], 'Truma': ['TRUMA'], 'Vestel': ['VESTEL_AC'], 'Voltas': ['VOLTAS'],
    'Whirlpool': ['WHIRLPOOL_AC'], 'York': ['YORK'],
}
# Local (Egyptian) brands: likely OEM protocols, best guess order, then the generic tail.
LOCAL = {
    'Sharp': ['SHARP_AC', 'GREE', 'KELVINATOR'],
    'Carrier': ['MIDEA', 'COOLIX', 'CARRIER_AC64', 'TOSHIBA_AC'],
    'Miraco': ['MIDEA', 'COOLIX', 'CARRIER_AC64', 'TOSHIBA_AC'],
    'Tornado': ['GREE', 'SHARP_AC', 'TOSHIBA_AC', 'MIDEA'],
    'El Araby': ['TOSHIBA_AC', 'SHARP_AC', 'GREE'],
    'Unionaire': ['MIDEA', 'COOLIX', 'GREE', 'TCL112AC', 'HAIER_AC'],
    'Fresh': ['GREE', 'MIDEA', 'COOLIX', 'TCL112AC', 'HAIER_AC'],
    'Gree': ['GREE', 'KELVINATOR'],
    'Kiriazi': ['GREE', 'MIDEA', 'COOLIX', 'TCL112AC'],
    'White Whale': ['MIDEA', 'COOLIX', 'GREE', 'TCL112AC'],
    'Zanussi': ['MIDEA', 'COOLIX', 'ELECTRA_AC', 'GREE'],
    'Beko': ['MIDEA', 'GREE', 'COOLIX', 'TCL112AC'],
    'Universal': ['GREE', 'MIDEA', 'COOLIX'],
    'Olympic': ['GREE', 'MIDEA', 'COOLIX'],
    'Hisense': ['KELON', 'COOLIX', 'MIDEA'],
    'Haier': ['HAIER_AC', 'HAIER_AC_YRW02', 'HAIER_AC160', 'HAIER_AC176'],
    'Midea': ['MIDEA', 'COOLIX'],
    'TCL': ['TCL112AC', 'COOLIX', 'MIDEA'],
    'General': ['FUJITSU_AC'],
    'Electrolux': ['MIDEA', 'COOLIX', 'ELECTRA_AC'],
}
TAIL = ['GREE', 'MIDEA', 'COOLIX', 'TCL112AC', 'HAIER_AC', 'HAIER_AC_YRW02', 'KELON', 'SHARP_AC', 'TOSHIBA_AC',
        'SAMSUNG_AC', 'LG', 'LG2', 'ELECTRA_AC', 'CARRIER_AC64', 'KELVINATOR', 'TECO', 'VESTEL_AC', 'DAIKIN',
        'MITSUBISHI_AC', 'PANASONIC_AC', 'HITACHI_AC', 'FUJITSU_AC', 'WHIRLPOOL_AC', 'TROTEC']


def build_ac(src):
    h = open(os.path.join(src, 'IRremoteESP8266.h')).read()
    body = re.search(r'enum decode_type_t\s*\{(.*?)\};', h, re.S).group(1)
    vals = {}; i = -1
    for line in body.split('\n'):
        line = line.split('//')[0].strip().rstrip(',')
        for part in [p.strip() for p in line.split(',') if p.strip()]:
            if '=' in part:
                n, v = [x.strip() for x in part.split('=')]
                i = int(v) if v.lstrip('-').isdigit() else vals.get(v, i)
            else:
                n = part; i += 1
            vals[n] = i
    ac = open(os.path.join(src, 'IRac.cpp')).read()
    s = ac[ac.index('bool IRac::isProtocolSupported'):]
    s = s[:s.index('default:')]
    sup = [x for x in re.findall(r'case decode_type_t::(\w+):', s)]

    def versions_for(protos, model_hint=None):
        out = []
        for p in protos:
            if p not in sup:
                continue
            ms = MODELS.get(p, [(None, -1)])
            if model_hint:
                f = [m for m in ms if m[0] and m[0] in model_hint]
                ms = f or ms
            for mn, mv in ms:
                label = p.replace('_AC', '').replace('_', ' ')
                if mn:
                    label += ' ' + mn
                out.append({'p': vals[p], 'pn': p, 'mo': mv, 'm': label})
        return out

    brands = collections.OrderedDict()
    md = open(os.path.join(os.path.dirname(src.rstrip('/')), 'SupportedProtocols.md')).read()
    for row in md.split('\n'):
        if not row.startswith('| [') or not row.rstrip().endswith('| Yes |'):
            continue
        cols = [c.strip() for c in row.strip().strip('|').split('|')]
        fam = re.match(r'\[(\w+)\]', cols[0]).group(1)
        brand = re.sub(r'\*|\[|\]|\(.*?\)', '', cols[1]).strip()
        modeltxt = cols[2] + ' ' + cols[3]
        if 'A/C' not in modeltxt and 'remote' not in modeltxt.lower() and fam not in FAMILY:
            continue
        protos = FAMILY.get(fam, [])
        hint = []
        for x in re.findall(r'\(([A-Z0-9_]+)', cols[2]):
            if x in sup and x not in hint: hint.append(x)
        if hint:
            protos = hint
        mh = (cols[3] + ' ' + cols[2]).replace('<BR>', ' ')
        vs = versions_for(protos, mh if mh.strip() else None)
        if not vs:
            continue
        k = bkey(brand)
        if k == 'coolix':
            continue
        b = brands.setdefault(k, {'n': display(brand), 'v': []})
        for v in vs:
            if v not in b['v']:
                b['v'].append(v)
    for name, protos in LOCAL.items():
        k = bkey(name)
        lst = versions_for(protos)
        existing = brands.get(k, {'n': name, 'v': []})['v']
        merged = []
        for v in lst + existing + versions_for(TAIL):
            if v not in merged:
                merged.append(v)
        brands[k] = {'n': display(name), 'v': merged}
    allv = []
    for v in versions_for(TAIL) + versions_for(sup):
        if v not in allv:
            allv.append(v)
    out = []
    for k, b in brands.items():
        e = {'id': k, 'n': b['n'], 'ar': AR.get(k, ''), 'c': len(b['v']), 'v': b['v']}
        if b['n'] in EGYPT['ac'] or name_in(k, EGYPT['ac']):
            e['eg'] = 1
        if name_in(k, POPULAR['ac']):
            e['pop'] = 1
        out.append(e)
    out.sort(key=lambda b: b['n'].lower())
    print('ac brands', len(out), 'all protocol versions', len(allv))
    return {'brands': out, 'all': allv}


def name_in(k, lst):
    return any(bkey(x) == k for x in lst)


if __name__ == '__main__':
    main()
