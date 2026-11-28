// Virtual time zone for a guest page. The host substitutes a validated IANA id for the token on the TZ line below.
// Scope: read-side APIs only (getters, toString family, toLocale*, Intl.DateTimeFormat). Setters, the multi-argument
// Date constructor and parsing of offset-less strings still use the device time zone. The clock itself is never changed.
(function () {
  try {
    var TZ = '__TZ__';
    var OD = Date, ODTF = Intl.DateTimeFormat, P = OD.prototype;
    var fmt;
    try {
      fmt = new ODTF('en-US', { timeZone: TZ, hourCycle: 'h23', year: 'numeric', month: 'numeric', day: 'numeric',
                                hour: 'numeric', minute: 'numeric', second: 'numeric' });
    } catch (e) { return; } // unknown zone: leave the genuine zone untouched
    var getTime = P.getTime;

    function offset(t) { // minutes to add to UTC to get the wall-clock time in TZ
      var p = fmt.formatToParts(new OD(t)), o = {};
      for (var i = 0; i < p.length; i++) if (p[i].type !== 'literal') o[p[i].type] = parseInt(p[i].value, 10);
      var asUtc = OD.UTC(o.year, o.month - 1, o.day, o.hour % 24, o.minute, o.second);
      return Math.round((asUtc - Math.floor(t / 1000) * 1000) / 60000);
    }
    function def(obj, name, fn) {
      Object.defineProperty(obj, name, { value: fn, writable: true, configurable: true, enumerable: false });
    }
    function local(t) { return new OD(t + offset(t) * 60000); }
    function pad(n, l) { n = String(n); while (n.length < (l || 2)) n = '0' + n; return n; }

    var getters = { getFullYear: 'getUTCFullYear', getMonth: 'getUTCMonth', getDate: 'getUTCDate', getDay: 'getUTCDay',
                    getHours: 'getUTCHours', getMinutes: 'getUTCMinutes', getSeconds: 'getUTCSeconds',
                    getMilliseconds: 'getUTCMilliseconds' };
    Object.keys(getters).forEach(function (name) {
      var utc = P[getters[name]];
      def(P, name, function () {
        var t = getTime.call(this);
        return t !== t ? NaN : utc.call(local(t));
      });
    });
    def(P, 'getTimezoneOffset', function () {
      var t = getTime.call(this);
      return t !== t ? NaN : -offset(t);
    });

    var DAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
    var MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
    function zoneName(t) {
      try {
        var p = new ODTF('en-US', { timeZone: TZ, timeZoneName: 'long' }).formatToParts(new OD(t));
        for (var i = 0; i < p.length; i++) if (p[i].type === 'timeZoneName') return p[i].value;
      } catch (e) { /* fall through */ }
      return TZ;
    }
    function dateStr(t) {
      var l = local(t);
      return DAYS[l.getUTCDay()] + ' ' + MONTHS[l.getUTCMonth()] + ' ' + pad(l.getUTCDate()) + ' ' + pad(l.getUTCFullYear(), 4);
    }
    function timeStr(t) {
      var l = local(t), off = offset(t), sign = off < 0 ? '-' : '+';
      off = Math.abs(off);
      return pad(l.getUTCHours()) + ':' + pad(l.getUTCMinutes()) + ':' + pad(l.getUTCSeconds()) +
             ' GMT' + sign + pad(Math.floor(off / 60)) + pad(off % 60) + ' (' + zoneName(t) + ')';
    }
    def(P, 'toString', function () { var t = getTime.call(this); return t !== t ? 'Invalid Date' : dateStr(t) + ' ' + timeStr(t); });
    def(P, 'toDateString', function () { var t = getTime.call(this); return t !== t ? 'Invalid Date' : dateStr(t); });
    def(P, 'toTimeString', function () { var t = getTime.call(this); return t !== t ? 'Invalid Date' : timeStr(t); });

    ['toLocaleString', 'toLocaleDateString', 'toLocaleTimeString'].forEach(function (name) {
      var orig = P[name];
      def(P, name, function (locales, options) {
        var o = Object.assign({}, options);
        if (o.timeZone === undefined) o.timeZone = TZ;
        return orig.call(this, locales, o);
      });
    });

    function DTF(locales, options) {
      var o = Object.assign({}, options);
      if (o.timeZone === undefined) o.timeZone = TZ;
      return new ODTF(locales, o);
    }
    DTF.prototype = ODTF.prototype;
    DTF.supportedLocalesOf = ODTF.supportedLocalesOf.bind(ODTF);
    Object.defineProperty(Intl, 'DateTimeFormat', { value: DTF, writable: true, configurable: true });
  } catch (e) { /* never break the page */ }
})();
