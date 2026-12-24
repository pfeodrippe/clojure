;; 27. (into to from) and update-vals keep the metadata of `to` only if its transient does. Collections of other
;;     libraries were never asked to do that: 1.12 put the metadata back itself.
;; With the contrib library: EXTRA_CP=<core.rrb-vector jar> run.sh 30 into_meta.clj
(println (clojure-version))
(when (try (require 'clojure.core.rrb-vector) true (catch java.io.FileNotFoundException _ (println "core.rrb-vector is not on the classpath, using only the type below")))
  (let [v (with-meta ((resolve 'clojure.core.rrb-vector/vector) 1 2) {:unit :cm})]
    (println "core.rrb-vector: (meta (into v [3]))        =>" (pr-str (meta (into v [3]))))
    (println "core.rrb-vector: (meta (into v (map inc) [3])) =>" (pr-str (meta (into v (map inc) [3]))))))
;; the smallest editable collection: a bag that counts its elements
(declare ->TBag)
(deftype Bag [m mta]
  clojure.lang.IObj (meta [_] mta) (withMeta [_ x] (Bag. m x))
  clojure.lang.IPersistentCollection (cons [_ x] (Bag. (update m x (fnil inc 0)) mta)) (empty [_] (Bag. {} mta)) (equiv [_ o] (and (instance? Bag o) (= m (.-m ^Bag o)))) (count [_] (reduce + (vals m))) (seq [_] (seq m))
  clojure.lang.IEditableCollection (asTransient [_] (->TBag (atom m))))
(deftype TBag [a] clojure.lang.ITransientCollection (conj [this x] (swap! a update x (fnil inc 0)) this) (persistent [_] (Bag. @a nil)))
(println "own type:        (meta (into bag [:a]))      =>" (pr-str (meta (into (Bag. {} {:unit :cm}) [:a]))))
