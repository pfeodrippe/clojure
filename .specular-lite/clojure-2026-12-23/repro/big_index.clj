;; known, ask/11080 (2021): get, contains?, find, assoc on vectors, strings and arrays cut an index to 32 bits
(println (clojure-version))
(defmacro t [& forms] `(do ~@(for [f forms] `(println (format "    %-62s" (pr-str '~f)) "=>" (try (pr-str ~f) (catch Throwable e# (.getSimpleName (class e#))))))))
(def i 4294967296)                      ; 2^32
(def v [:a :b :c])
(t (get v i) (v i) (contains? v i) (find v i) (assoc v i :X) (assoc v (+ i 1) :X) (update v i str) (get-in {:v v} [:v i]) (get-in v [18446744073709551617N]) (select-keys v [i]) (reduce-kv (fn [a k x] (assoc a k x)) v {i :X})
   (nth v i) (nth v i :none) (get (transient v) i) (persistent! (assoc! (transient v) i :X)) (contains? (transient v) i) (get (subvec v 1) i) (assoc (subvec v 1) i :X) ((vector-of :int 1 2) i) (get (vector-of :int 1 2) i)
   (get "abc" i) (contains? "abc" i) (get (long-array 3) i) (contains? (long-array 3) i) (nth "abc" i :none) (get {0 :zero} i) (let [[a] v {x i} v] x) (.get ^java.util.List v 0))
