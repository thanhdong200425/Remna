import Head from "expo-router/head";

import { LandingPage } from "@/components/landing-page/landing-page.web";

export default function LandingRoute() {
  return (
    <>
      <Head>
        <title>Remna — Turn screenshots into actions</title>
        <meta
          content="Share a screenshot with Remna and turn it into a calendar event or vocabulary you can use."
          name="description"
        />
        <meta content="#f4f1ea" name="theme-color" />
      </Head>
      <LandingPage />
    </>
  );
}
