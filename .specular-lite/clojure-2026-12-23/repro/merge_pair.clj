(println "clojure" (clojure-version))
(defmacro t [e] `(println '~e "=>" (try (pr-str ~e) (catch Throwable e# (str (.getSimpleName (class e#)) ": " (ex-message e#))))))
(t (merge {:a 1} [:b 2]))
(t (merge {:a 1} (first {:b 2})))
(t (merge nil [:b 2]))
(t (reduce merge {} {:a 1 :b 2}))
(t (conj {:a 1} [:b 2]))
(defn lit [ks] (str "{" (apply str (map #(str % " 1 ") ks)) "}"))
(doseq [n [5 9 20 63 64 65 100]]
  (let [ks (map #(str ":k" %) (range n)) dup (concat ks [":k3"])]
    (println n "keys: read" (try (count (read-string (lit ks))) (catch Throwable e (ex-message e))) "| dup read" (try (count (read-string (lit dup))) (catch Throwable e (ex-message e)))
      "| dup at run time" (try (count (eval (list 'let ['x :k3] (read-string (str "{x 1 " (apply str (map #(str % " 1 ") ks)) "}"))))) (catch Throwable e (ex-message e))) (class (read-string (lit ks))))))
