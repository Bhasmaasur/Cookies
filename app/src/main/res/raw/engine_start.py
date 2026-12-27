"""Cookies starts Python with this, ahead of need: it loads yt-dlp, then waits for one line of JSON on its input with the
arguments to run it with. Without it every link paid for starting Python, reading a megabyte of source, and working
through YouTube's script from the beginning.

    engine_start.py run ENGINE
    engine_start.py compile ENGINE COPY

COPY is ENGINE with its source already compiled, which loads in about a third of the time.
"""
import json
import os
import queue
import signal
import sys
import tempfile
import threading

answers = queue.Queue()


def compiled(engine, copy):
    import importlib.util
    import zipfile
    from importlib._bootstrap_external import _code_to_hash_pyc
    os.nice(10)
    with zipfile.ZipFile(engine) as old, zipfile.ZipFile(copy, 'w', zipfile.ZIP_DEFLATED, compresslevel=3) as new:
        for name in old.namelist():
            data = old.read(name)
            if name.endswith('.py') and name != '__main__.py':
                code = compile(data, name, 'exec', dont_inherit=True)
                name, data = name + 'c', _code_to_hash_pyc(code, importlib.util.source_hash(data), False)
            new.writestr(zipfile.ZipInfo(name), data, zipfile.ZIP_DEFLATED)
    with open(copy, 'rb') as f:
        os.fsync(f.fileno())


def solved_by_the_app(script, app_solves):
    """Cookies runs the script in the phone's web engine, which is many times faster than QuickJS. None if it can't."""
    with tempfile.NamedTemporaryFile('w', suffix='.js', delete=False, encoding='utf-8') as f:
        f.write(script)
    try:
        sys.stdout.write(f'\n[Cookies] solve {f.name}\n')
        sys.stdout.flush()
        return answers.get(timeout=30)
    except queue.Empty:
        app_solves.clear()  # An answer that comes later would be taken for the next one's.
        return None
    finally:
        os.unlink(f.name)


def remember_youtubes_script(app_solves):
    """YouTube's player script is megabytes long and the same for every video until the next one comes out, yet yt-dlp
    fetches and prepares it for each. It can keep the prepared one, but leaves that off as it never tidies up. Cookies
    tidies (SiteEngine), so here it's on. Only this is kept: no address, title or account."""
    from yt_dlp.cache import Cache
    keep = {'challenge-solver', 'youtube-sigfuncs', 'youtube-sts'}
    load, store = Cache.load, Cache.store

    def load_some(self, section, key, dtype='json', default=None, **more):
        return load(self, section, key, dtype, default, **more) if section in keep else default

    def store_some(self, section, key, data, dtype='json'):
        if section in keep:
            store(self, section, key, data, dtype)

    Cache.load, Cache.store = load_some, store_some

    from yt_dlp.extractor.youtube import YoutubeIE
    from yt_dlp.extractor.youtube.jsc._builtin.ejs import EJSBaseJCP
    from yt_dlp.extractor.youtube.jsc._builtin.quickjs import QuickJSJCP
    if EJSBaseJCP._ENABLE_PREPROCESSED_PLAYER_CACHE is not False:
        return  # yt-dlp has its own way by now.
    solve, quickjs = EJSBaseJCP._real_bulk_solve, QuickJSJCP._run_js_runtime

    def run_script(self, script):
        return app_solves and self._ENABLE_PREPROCESSED_PLAYER_CACHE and solved_by_the_app(script, app_solves) or quickjs(self, script)

    QuickJSJCP._run_js_runtime = run_script

    def solve_with_kept(self, requests):
        requests = list(requests)
        try:
            self._ENABLE_PREPROCESSED_PLAYER_CACHE = True
            answers = list(solve(self, requests))
            if len(answers) == len(requests) and not any(a.error for a in answers):
                return answers
        except Exception:
            pass
        # Whatever was wrong with the kept one or the app's answer: from the beginning, as yt-dlp does by itself.
        self._ENABLE_PREPROCESSED_PLAYER_CACHE = False
        return list(solve(self, requests))

    EJSBaseJCP._real_bulk_solve = solve_with_kept

    # The number in the script that says which one it is, so that it needn't be fetched for that alone.
    recall, note = YoutubeIE._load_player_data_from_cache, YoutubeIE._store_player_data_to_cache

    def recall_more(self, name, player_url, *keys, use_disk_cache=False):
        return recall(self, name, player_url, *keys, use_disk_cache=use_disk_cache or name == 'sts')

    def note_more(self, data, name, player_url, *keys, use_disk_cache=False):
        return note(self, data, name, player_url, *keys, use_disk_cache=use_disk_cache or name == 'sts')

    YoutubeIE._load_player_data_from_cache, YoutubeIE._store_player_data_to_cache = recall_more, note_more


def run(engine):
    # A group of its own, so that what the engine starts (QuickJS, FFmpeg) stops with it.
    try:
        os.setsid()
    except OSError:
        pass
    sys.path.insert(0, engine)
    import yt_dlp
    from yt_dlp.extractor import extractors  # noqa: F401
    app_solves = []
    try:
        remember_youtubes_script(app_solves)
    except Exception as e:  # A later yt-dlp that works differently: slower, but it works.
        print(f'[Cookies] Reads without the kept script: {e!r}', file=sys.stderr)
    line = sys.stdin.readline()
    if not line:
        return
    work = json.loads(line)
    if work['solves']:
        app_solves.append(True)

    def until_cookies_lets_go():
        for answer in sys.stdin:
            answers.put(json.loads(answer))
        if os.getpgrp() == os.getpid():
            os.killpg(0, signal.SIGKILL)
        os._exit(1)

    threading.Thread(target=until_cookies_lets_go, daemon=True).start()
    sys.argv = ['yt-dlp', *work['args']]
    yt_dlp.main()


if __name__ == '__main__':
    if sys.argv[1] == 'compile':
        compiled(sys.argv[2], sys.argv[3])
    else:
        run(sys.argv[2])
