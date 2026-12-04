package go;

/* JADX INFO: loaded from: classes2.dex */
public abstract class Universe {
  private static native void _init();

  public static void touch() {}

  static {
    Seq.touch();
    _init();
  }

  private Universe() {}

  public static final class proxyerror extends Exception implements Seq.Proxy, error {
    private final int refnum;

    @Override // go.error
    public native String error();

    public proxyerror(int i) {
      this.refnum = i;
      Seq.trackGoRef(i, this);
    }

    @Override // go.Seq.GoObject
    public final int incRefnum() {
      Seq.incGoRef(this.refnum, this);
      return this.refnum;
    }

    @Override // java.lang.Throwable
    public String getMessage() {
      return error();
    }
  }
}
