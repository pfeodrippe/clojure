(import '[java.nio.file FileSystems Files])
(def fs (FileSystems/getFileSystem (java.net.URI. "jrt:/")))
(def names
  (with-open [s (Files/walk (.getPath fs "/modules" (into-array String [])) (make-array java.nio.file.FileVisitOption 0))]
    (doall (for [p (iterator-seq (.iterator s)) :let [n (str p)] :when (and (re-find #"^/modules/java\.(base|sql|xml|net.http|desktop|logging)/java" n) (.endsWith n ".class"))]
             (-> n (.replaceFirst "/modules/[^/]+/" "") (.replace ".class" "") (.replace "/" "."))))))
(def total (atom 0))
(doseq [n (sort names)]
  (when-let [c (try (Class/forName n false (ClassLoader/getSystemClassLoader)) (catch Throwable _))]
    (when (java.lang.reflect.Modifier/isPublic (.getModifiers c))
      (doseq [[nm ar st] (sort (set (map (fn [m] [(.getName m) (.getParameterCount m) (java.lang.reflect.Modifier/isStatic (.getModifiers m))]) (.getMethods c))))]
        (swap! total inc)
        (println n nm ar st (sort (map str (clojure.lang.Reflector/getMethods c ar nm st))))))))
(println "TOTAL" @total)
(System/exit 0)
