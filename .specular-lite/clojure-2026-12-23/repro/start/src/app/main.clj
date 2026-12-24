(ns app.main (:require [app.core]) (:gen-class :name app.Main :methods [^:static [add [long] long]]))
(defn -add [x] (inc x))
