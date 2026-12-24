;; 29. The docstring of clojure.core/selector (1.13): "Throws an exception if the argument is not a map."
(println (clojure-version))
(when-not (resolve 'selector) (println "no selector in this version") (System/exit 0))
(doseq [x [{:a 1 :b 2} 5 "abc" [1 2] #{:a} nil]]
  (println (pr-str x) "=>" (for [m '[{:keys [a] :select s} {:keys [a] :all s} {:keys [a] :excess s} {:keys! [a] :missing s}]]
                             (try (pr-str ((eval (list 'selector m)) x)) (catch Throwable e (.getSimpleName (class e)))))))
