package com.massi.agente;
import android.view.Surface;
interface IGuscio {
    int crea(in Surface s, int w, int h, int dpi) = 1;
    void chiudi(int id) = 2;
    String comando(in String[] c) = 3;
    void destroy() = 16777114;
}
