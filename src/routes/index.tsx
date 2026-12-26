import { createFileRoute } from "@tanstack/react-router";
import { KlinikaApp } from "@/components/klinika-app";

export const Route = createFileRoute("/")({ component: KlinikaApp });
