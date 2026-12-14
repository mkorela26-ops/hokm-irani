using UnityEngine;
using UnityEngine.Rendering;
using UnityEngine.Rendering.Universal;

namespace HokmIrani.UnityClient
{
    /// <summary>
    /// Selects a conservative mobile quality tier before the table scene loads.
    /// Scene lighting, URP assets and real room prefabs are added in later migration steps.
    /// </summary>
    public sealed class HokmQualityBootstrap : MonoBehaviour
    {
        [SerializeField] private int targetFrameRate = 60;
        [SerializeField] private bool allowHighTierOnPowerfulDevices = true;

        private void Awake()
        {
            Application.targetFrameRate = targetFrameRate;
            QualitySettings.vSyncCount = 0;
            QualitySettings.maxQueuedFrames = 2;

            int tier = SelectTier();
            QualitySettings.SetQualityLevel(tier, true);

            // Avoid forcing Vulkan: Unity/Android chooses a supported graphics API
            // from Player Settings and falls back according to the device.
            Screen.sleepTimeout = SleepTimeout.NeverSleep;
        }

        private int SelectTier()
        {
            int memoryMb = SystemInfo.systemMemorySize;
            int gpuMb = SystemInfo.graphicsMemorySize;
            bool powerful = memoryMb >= 6000 && gpuMb >= 1500 &&
                            SystemInfo.processorCount >= 8;

            if (allowHighTierOnPowerfulDevices && powerful)
                return Mathf.Clamp(QualitySettings.names.Length - 1, 0, 2);

            if (memoryMb >= 3500 && gpuMb >= 700)
                return Mathf.Clamp(1, 0, QualitySettings.names.Length - 1);

            return 0;
        }
    }
}
