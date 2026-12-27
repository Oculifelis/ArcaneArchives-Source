package com.aranaira.arcanearchives;
import java.util.*;

/** Names, models and default charges of the gems. No Minecraft classes, so it is safe before registration. */
public final class GemDefinitions {
    public record Definition(String cut,String color,int normal,int upgraded) {}
    public static final Map<String,Definition> ALL=new LinkedHashMap<>();
    static{
        def("slaughtergleam","asscher","red",30,150);def("murdergleam","asscher","yellow",30,150);
        def("agegleam","asscher","green",30,150);def("cleansegleam","asscher","blue",30,150);
        def("switchgleam","asscher","purple",30,150);def("salvegleam","asscher","pink",30,150);
        def("munchstone","oval","black",60,240);def("orderstone","oval","pink",100,400);
        def("mindspindle","pampel","green",800,3600);def("elixirspindle","pampel","purple",5,20);
        def("mountaintear","pendeloque","orange",25,100);def("rivertear","pendeloque","blue",25,100);
        def("parchtear","pendeloque","black",8000,27000);def("phoenixway","trillion","orange",75,300);
        def("stormway","trillion","yellow",30,150);
    }
    private static void def(String id,String cut,String color,int normal,int up){ALL.put(id,new Definition(cut,color,normal,up));}
}
