;; Clojure's own class multimethods: for which classes does the outcome depend on the order (a best method exists, but two lesser ones conflict), and for which is there no best one?
(println (clojure-version))
(require '[clojure.pprint :as pp] '[clojure.java.io :as io] '[clojure.reflect] '[clojure.datafy] '[clojure.test] 'clojure.core.reducers 'clojure.data 'clojure.xml 'clojure.zip 'clojure.inspector)
(defrecord Rec [a])
(def prefers*? (fn [m x y] (let [pt (prefers m)] ((fn p [x y] (or (contains? (get pt x) y) (some #(p x %) (parents y)) (some #(p % y) (parents x)))) x y))))
(defn dom [m a b] (or (= a b) (isa? a b) (prefers*? m a b)))
(def mods (.modules (java.lang.ModuleLayer/boot)))
(def jdk (with-open [fs (java.nio.file.FileSystems/newFileSystem (java.net.URI. "jrt:/") {})]
           (with-open [s (java.nio.file.Files/walk (.getPath fs "/modules/java.base" (make-array String 0)) (make-array java.nio.file.FileVisitOption 0))] (vec (keep #(second (re-matches #"/modules/java.base/(java/.*)\.class" (str %))) (iterator-seq (.iterator s)))))))
(defn load* [n] (try (Class/forName (.replace ^String n "/" ".") false (.getContextClassLoader (Thread/currentThread))) (catch Throwable _ nil)))
(def clj (keep #(second (re-matches #".*?/(clojure/.*)\.class" (.replace (str %) "\\" "/"))) (let [u (io/resource "clojure/lang/RT.class")] (if (= "file" (.getProtocol u)) (file-seq (.. (io/file u) getParentFile getParentFile)) (map #(str "x/" (.getName ^java.util.zip.ZipEntry %)) (enumeration-seq (.entries (.getJarFile ^java.net.JarURLConnection (.openConnection u)))))))))
(def classes (remove #(or (nil? %) (.isInterface ^Class %) (java.lang.reflect.Modifier/isAbstract (.getModifiers ^Class %))) (concat [Rec clojure.lang.PersistentTreeMap] (map load* (concat jdk clj)))))
(println (count classes) "concrete classes")
(doseq [[nm m] {"print-method" print-method "print-dup" print-dup "simple-dispatch" pp/simple-dispatch "code-dispatch" pp/code-dispatch}]
  (let [r (group-by first (for [c classes :let [ks (filter #(and (class? %) (isa? c %)) (keys (methods m))) best (filter (fn [k] (every? #(dom m k %) ks)) ks) conf (for [a ks b ks :when (and (neg? (compare (str a) (str b))) (not (dom m a b)) (not (dom m b a)))] [a b])] :when (seq conf)]
                      [(if (seq best) :ORDER-DECIDES :never-works) c best (first conf)]))]
    (println nm (update-vals r count)) (doseq [[k v] r [_ c b x] (take 14 v)] (println "   " k (.getName ^Class c) "best" (map #(.getSimpleName ^Class %) b) "conflict" (map #(.getSimpleName ^Class %) x)))))
