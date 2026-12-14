// Minimal Unity attribute stubs so the pure Hokm rules layer can be tested
// with the .NET SDK on CI without requiring a licensed Unity Editor installation.
namespace UnityEngine
{
    [System.AttributeUsage(System.AttributeTargets.Field)]
    internal sealed class SerializeField : System.Attribute { }

    [System.AttributeUsage(System.AttributeTargets.Field)]
    internal sealed class RangeAttribute : System.Attribute
    {
        public RangeAttribute(float min, float max) { }
    }
}
